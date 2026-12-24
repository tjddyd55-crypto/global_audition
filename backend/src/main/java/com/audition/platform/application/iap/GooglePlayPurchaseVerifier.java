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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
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
        String url = productPurchaseUrl(packageName, productId, token);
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
                int quantity = json.path("quantity").asInt(1);
                if (quantity != 1) {
                    return StorePurchaseVerification.rejected("GOOGLE_QUANTITY_NOT_ONE");
                }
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
                String ledgerEnvironment = ledgerEnvironmentFromPlay(json);
                if (ledgerEnvironment == null) {
                    return StorePurchaseVerification.rejected("GOOGLE_PURCHASE_TYPE_UNSUPPORTED");
                }
                String orderId = json.path("orderId").asText(token);
                return new StorePurchaseVerification(
                        true, orderId, token, mappedUser, productId, ledgerEnvironment, null, json);
            }
        } catch (IOException ex) {
            log.warn("[iap] Google verify IO error", ex);
            return StorePurchaseVerification.rejected("GOOGLE_VERIFY_IO");
        }
    }

    /**
     * Re-query Play API for RTDN/voided handling. Does not grant credits — confirms purchase row exists.
     */
    public PlayPurchaseSnapshot fetchPurchaseSnapshot(String productId, String token) {
        if (!configured || productId == null || productId.isBlank() || token == null || token.isBlank()) {
            return PlayPurchaseSnapshot.unavailable();
        }
        String packageName = properties.getAndroidPackageName();
        String url = productPurchaseUrl(packageName, productId, token);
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
                    return PlayPurchaseSnapshot.unavailable();
                }
                JsonNode json = objectMapper.readTree(body);
                return new PlayPurchaseSnapshot(
                        true,
                        json.path("purchaseState").asInt(-1),
                        json.path("consumptionState").asInt(-1),
                        json.path("obfuscatedExternalAccountId").asText(null),
                        json.path("orderId").asText(null),
                        json);
            }
        } catch (IOException ex) {
            log.warn("[iap] Google snapshot IO error", ex);
            return PlayPurchaseSnapshot.unavailable();
        }
    }

    public record PlayPurchaseSnapshot(
            boolean ok,
            int purchaseState,
            int consumptionState,
            String obfuscatedAccountId,
            String orderId,
            JsonNode raw) {
        static PlayPurchaseSnapshot unavailable() {
            return new PlayPurchaseSnapshot(false, -1, -1, null, null, null);
        }

        boolean refundedOrCanceled() {
            return ok && purchaseState == 1;
        }
    }

    /**
     * Play {@code purchaseType} is present only for non-standard flows. {@code 0} is a license-tester purchase
     * and must be recorded as TEST so it never enters live settlement. A missing field is a real-money purchase.
     */
    static String ledgerEnvironmentFromPlay(JsonNode json) {
        if (json == null || !json.has("purchaseType") || json.get("purchaseType").isNull()) {
            return IapEnvironmentGuard.ENV_LIVE;
        }
        int purchaseType = json.path("purchaseType").asInt(-1);
        if (purchaseType == 0) {
            return IapEnvironmentGuard.ENV_TEST;
        }
        return null;
    }

    static String productPurchaseUrl(String packageName, String productId, String token) {
        return "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/"
                + URLEncoder.encode(packageName, StandardCharsets.UTF_8)
                + "/purchases/products/"
                + URLEncoder.encode(productId, StandardCharsets.UTF_8)
                + "/tokens/"
                + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }

    static UUID parseObfuscatedUser(String obfuscated, UUID expected) {
        if (obfuscated == null || obfuscated.isBlank()) {
            return null;
        }
        try {
            UUID parsed = UUID.fromString(obfuscated.trim());
            return parsed.equals(expected) ? parsed : null;
        } catch (IllegalArgumentException ex) {
            return expected.toString().equalsIgnoreCase(obfuscated.trim()) ? expected : null;
        }
    }
}