package com.audition.platform.application.iap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class GooglePlayAccessTokenProvider {

    private static final String SCOPE = "https://www.googleapis.com/auth/androidpublisher";

    private final ObjectMapper objectMapper;
    private final OkHttpClient http;
    private final String clientEmail;
    private final PrivateKey privateKey;
    private final AtomicReference<CachedToken> cached = new AtomicReference<>();

    public GooglePlayAccessTokenProvider(
            ObjectMapper objectMapper,
            @Value("${GOOGLE_PLAY_SERVICE_ACCOUNT_JSON:}") String serviceAccountJson) {
        this.objectMapper = objectMapper;
        this.http = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build();
        if (serviceAccountJson == null || serviceAccountJson.isBlank()) {
            this.clientEmail = null;
            this.privateKey = null;
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(serviceAccountJson);
            this.clientEmail = node.path("client_email").asText(null);
            String pem = node.path("private_key").asText(null);
            this.privateKey = pem == null ? null : readPrivateKey(pem);
        } catch (IOException ex) {
            throw new IllegalStateException("GOOGLE_PLAY_SERVICE_ACCOUNT_JSON_INVALID", ex);
        }
    }

    public String accessToken() throws IOException {
        if (clientEmail == null || privateKey == null) {
            throw new IOException("GOOGLE_PLAY_NOT_CONFIGURED");
        }
        CachedToken current = cached.get();
        if (current != null && current.validUntil.isAfter(Instant.now().plusSeconds(60))) {
            return current.token;
        }
        String assertion = buildJwt();
        Request request = new Request.Builder()
                .url("https://oauth2.googleapis.com/token")
                .post(new FormBody.Builder()
                        .add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer")
                        .add("assertion", assertion)
                        .build())
                .build();
        try (Response response = http.newCall(request).execute()) {
            String body = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                throw new IOException("GOOGLE_TOKEN_HTTP_" + response.code() + ": " + body);
            }
            JsonNode json = objectMapper.readTree(body);
            String token = json.path("access_token").asText();
            long expiresIn = json.path("expires_in").asLong(3600);
            cached.set(new CachedToken(token, Instant.now().plusSeconds(expiresIn)));
            return token;
        }
    }

    private String buildJwt() {
        Instant now = Instant.now();
        return Jwts.builder()
                .header().add("typ", "JWT").and()
                .issuer(clientEmail)
                .subject(clientEmail)
                .audience().add("https://oauth2.googleapis.com/token").and()
                .claim("scope", SCOPE)
                .issuedAt(java.util.Date.from(now))
                .expiration(java.util.Date.from(now.plusSeconds(3600)))
                .signWith(privateKey)
                .compact();
    }

    private static PrivateKey readPrivateKey(String pem) throws IOException {
        String normalized = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        byte[] decoded = Base64.getDecoder().decode(normalized.getBytes(StandardCharsets.UTF_8));
        try {
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(decoded));
        } catch (Exception ex) {
            throw new IOException("GOOGLE_PRIVATE_KEY_PARSE", ex);
        }
    }

    private record CachedToken(String token, Instant validUntil) {}
}