package com.audition.platform.application.notifications;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * APNs HTTP/2 전송. 자격 증명이 없으면 성공으로 위장하지 않고 {@link Result#disabled()} 를 돌려준다.
 */
@Component
public class ApnsClient {
    private static final Logger log = LoggerFactory.getLogger(ApnsClient.class);
    private static final Duration JWT_TTL = Duration.ofMinutes(50);

    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_2)
            .connectTimeout(Duration.ofSeconds(4))
            .build();
    private final AtomicReference<CachedJwt> cached = new AtomicReference<>();

    public ApnsClient(ObjectMapper json) {
        this.json = json;
    }

    public Result send(ApnsCredentials credentials, String deviceToken, Map<String, Object> payload) {
        if (credentials == null || !credentials.complete()) {
            log.warn("event=apns_disabled reason=credentials_missing");
            return Result.disabled();
        }
        try {
            HttpResponse<String> response = http.send(request(credentials, deviceToken, payload),
                    HttpResponse.BodyHandlers.ofString());
            return interpret(response);
        } catch (IOException ex) {
            log.warn("event=apns_transport_error");
            return Result.retry("TRANSPORT");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return Result.retry("INTERRUPTED");
        }
    }

    private HttpRequest request(ApnsCredentials credentials, String deviceToken, Map<String, Object> payload)
            throws IOException {
        String jwt = bearer(credentials);
        return HttpRequest.newBuilder(URI.create(credentials.host() + "/3/device/" + deviceToken))
                .timeout(Duration.ofSeconds(8))
                .header("authorization", "bearer " + jwt)
                .header("apns-topic", credentials.bundleId().trim())
                .header("apns-push-type", "alert")
                .header("apns-priority", "10")
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                .build();
    }

    private String bearer(ApnsCredentials credentials) {
        CachedJwt current = cached.get();
        Instant now = Instant.now();
        if (current != null && current.expiresAt().isAfter(now) && current.keyId().equals(credentials.keyId())) {
            return current.token();
        }
        String token = ApnsJwtFactory.create(credentials, now);
        cached.set(new CachedJwt(credentials.keyId(), token, now.plus(JWT_TTL)));
        return token;
    }

    private Result interpret(HttpResponse<String> response) {
        int status = response.statusCode();
        String apnsId = response.headers().firstValue("apns-id").orElse(null);
        if (status == 200) {
            return Result.delivered(apnsId);
        }
        String reason = reasonOf(response.body());
        if (status == 410 || "Unregistered".equals(reason) || "BadDeviceToken".equals(reason)) {
            return Result.unregistered(reason == null ? "UNREGISTERED" : reason);
        }
        if (status == 429 || status >= 500) {
            return Result.retry(reason == null ? "APNS_" + status : reason);
        }
        log.warn("event=apns_rejected status={} reason={}", status, reason == null ? "UNKNOWN" : reason);
        return Result.failed(reason == null ? "APNS_REJECTED" : reason);
    }

    private String reasonOf(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return json.readTree(body).path("reason").asText(null);
        } catch (IOException ex) {
            return null;
        }
    }

    public record Result(Kind kind, String apnsId, String errorCode) {
        public enum Kind { DELIVERED, DISABLED, RETRY, UNREGISTERED, FAILED }

        static Result delivered(String apnsId) { return new Result(Kind.DELIVERED, apnsId, null); }
        static Result disabled() { return new Result(Kind.DISABLED, null, "APNS_DISABLED"); }
        static Result retry(String code) { return new Result(Kind.RETRY, null, code); }
        static Result unregistered(String code) { return new Result(Kind.UNREGISTERED, null, code); }
        static Result failed(String code) { return new Result(Kind.FAILED, null, code); }
    }

    private record CachedJwt(String keyId, String token, Instant expiresAt) {}
}
