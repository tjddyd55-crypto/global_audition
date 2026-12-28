package com.audition.platform.application.social;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Facebook Graph 서버 호출. 앱 시크릿과 액세스 토큰은 로그에 남기지 않는다.
 */
@Component
public class FacebookGraphClient implements FacebookGraphApi {
    static final String GRAPH_VERSION = "v25.0";
    private static final String GRAPH_HOST = "graph.facebook.com";

    private final SocialLoginProperties properties;
    private final ObjectMapper objectMapper;
    private final OkHttpClient http;

    public FacebookGraphClient(SocialLoginProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.http = new OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .build();
    }

    @Override
    public FacebookDebugToken debugToken(String inputToken) {
        requireConfigured();
        HttpUrl url = graphUrl("debug_token")
                .addQueryParameter("input_token", inputToken)
                .addQueryParameter("access_token", properties.facebookAppId() + "|" + properties.facebookAppSecret())
                .build();
        JsonNode data = get(url).path("data");
        return new FacebookDebugToken(
                data.path("is_valid").asBoolean(false),
                text(data, "app_id"),
                text(data, "user_id"),
                longOrNull(data, "expires_at"),
                longOrNull(data, "data_access_expires_at"));
    }

    @Override
    public FacebookProfile fetchMe(String userAccessToken) {
        requireConfigured();
        String proof = FacebookCrypto.hmacSha256Hex(userAccessToken, properties.facebookAppSecret());
        HttpUrl url = graphUrl("me")
                .addQueryParameter("fields", "id,name,email")
                .addQueryParameter("access_token", userAccessToken)
                .addQueryParameter("appsecret_proof", proof)
                .build();
        JsonNode body = get(url);
        return new FacebookProfile(text(body, "id"), text(body, "name"), text(body, "email"));
    }

    private JsonNode get(HttpUrl url) {
        Request request = new Request.Builder().url(url).get().build();
        try (Response response = http.newCall(request).execute()) {
            String payload = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                throw unauthorized();
            }
            JsonNode body = objectMapper.readTree(payload);
            if (body.has("error")) {
                throw unauthorized();
            }
            return body;
        } catch (IOException ex) {
            throw unauthorized();
        }
    }

    private HttpUrl.Builder graphUrl(String path) {
        return new HttpUrl.Builder()
                .scheme("https")
                .host(GRAPH_HOST)
                .addPathSegment(GRAPH_VERSION)
                .addPathSegment(path);
    }

    private void requireConfigured() {
        if (!properties.facebookEnabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SOCIAL_LOGIN_NOT_CONFIGURED");
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return text == null || text.isBlank() ? null : text;
    }

    private static Long longOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.canConvertToLong()) {
            return null;
        }
        return value.asLong();
    }

    private static ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "SOCIAL_TOKEN_INVALID");
    }
}
