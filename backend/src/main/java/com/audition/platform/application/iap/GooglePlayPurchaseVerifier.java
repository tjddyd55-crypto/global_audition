package com.audition.platform.application.iap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Google Play Developer API product purchase verification. Requires a configured service account.
 */
@Component
public class GooglePlayPurchaseVerifier implements StorePurchaseVerifier {

    private static final Logger log = LoggerFactory.getLogger(GooglePlayPurchaseVerifier.class);

    private final IapGuardProperties properties;
    private final GooglePlayAccessTokenProvider accessTokens;
    private final ObjectMapper objectMapper;
    private final OkHttpClient http;
    private final boolean configured;

    public GooglePlayPurchaseVerifier(
            IapGuardProperties properties,
            GooglePlayAccessTokenProvider accessTokens,
            ObjectMapper objectMapper,
            @Value("${GOOGLE_PLAY_SERVICE_ACCOUNT_JSON:}") String serviceAccountJson) {
        this.properties = properties;
        this.accessTokens = accessTokens;
        this.objectMapper = objectMapper;
        this.configured = serviceAccountJson != null && !serviceAccountJson.isBlank();
        this.http = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build();
    }

    @Override
    public IapChannel channel() {
        return IapChannel.GOOGLE_PLAY;
    }

    public boolean configured() {
        return configured;
    }

    @Override
    public StorePurchaseVerification verify(VerifyStorePurchaseCommand command) {
        if (!configured) {
            return StorePurchaseVerification.rejected("GOOGLE_PLAY_NOT_CONFIGURED");
        }
        String token = command.purchaseToken();
        if (token == null || token.isBlank()) {
            return StorePurchaseVerification.rejected("PURCHASE_TOKEN_MISSING");
        }
        String packageName = properties.getAndroidPackageName();
        String productId = command.storeProductId();
        String url = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/"
                + packageName + "/purchases/products/" + productId + "/tokens/" + token;
        try {
            String accessToken = accessTokens.accessToken();
            Request request = new Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer " + accessToken)
                    .get()
                    .build();
            try (Response response = http.newCall(request).execute()) {
                String body = response.body() == null ? "" : response.body().string();
                if (!response.isSuccessful()) {
                    log.warn("[iap] Google verify HTTP {} product={}", response.code(), productId);
                    return StorePurchaseVerification.rejected("GOOGLE_VERIFY_HTTP_" + response.code());
                }
                JsonNode json = objectMapper.readTree(body);
                int purchaseState = json.path("purchaseState").asInt(-1);
                if (purchaseState != 0) {
                    return StorePurchaseVerification.rejected("GOOGLE_PURCHASE_STATE_" + purchaseState);
                }
                int consumptionState = json.path("consumptionState").asInt(0);
                if (consumptionState == 1) {
                    return StorePurchaseVerification.rejected("GOOGLE_ALREADY_CONSUMED");
                }
                String obfuscated = json.path("obfuscatedExternalAccountId").asText(null);
                UUID mappedUser = parseObfuscatedUser(obfuscated, command.userId());
                if (mappedUser == null) {
                    return StorePurchaseVerification.rejected("GOOGLE_ACCOUNT_MAPPING");
                }
                String orderId = json.path("orderId").asText(token);
                String env = command.environment() != null ? command.environment() : "TEST";
                return new StorePurchaseVerification(
                        true, orderId, token, mappedUser, productId, env, null, json);
            }
        } catch (IOException ex) {
            log.warn("[iap] Google verify IO error", ex);
            return StorePurchaseVerification.rejected("GOOGLE_VERIFY_IO");
        }
    }

    private static UUID parseObfuscatedUser(String obfuscated, UUID expected) {
        if (obfuscated == null || obfuscated.isBlank()) {
            return expected;
        }
        try {
            UUID parsed = UUID.fromString(obfuscated.trim());
            return parsed.equals(expected) ? parsed : null;
        } catch (IllegalArgumentException ex) {
            return expected.toString().equalsIgnoreCase(obfuscated.trim()) ? expected : null;
        }
    }
}