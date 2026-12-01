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
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * App Store Server API transaction lookup. StoreKit 2 signed transactions are verified server-side via Apple API.
 */
@Component
public class AppleStorePurchaseVerifier implements StorePurchaseVerifier {

    private static final Logger log = LoggerFactory.getLogger(AppleStorePurchaseVerifier.class);

    private final IapGuardProperties properties;
    private final AppleStoreAccessTokenProvider accessTokens;
    private final ObjectMapper objectMapper;
    private final OkHttpClient http;
    private final boolean configured;
    private final boolean sandbox;

    public AppleStorePurchaseVerifier(
            IapGuardProperties properties,
            AppleStoreAccessTokenProvider accessTokens,
            ObjectMapper objectMapper,
            @Value("${APPLE_IAP_KEY_ID:}") String keyId,
            @Value("${APPLE_IAP_ISSUER_ID:}") String issuerId,
            @Value("${APPLE_IAP_PRIVATE_KEY:}") String privateKey,
            @Value("${APPLE_IAP_SANDBOX:true}") boolean sandbox) {
        this.properties = properties;
        this.accessTokens = accessTokens;
        this.objectMapper = objectMapper;
        this.sandbox = sandbox;
        this.configured = keyId != null && !keyId.isBlank()
                && issuerId != null && !issuerId.isBlank()
                && privateKey != null && !privateKey.isBlank();
        this.http = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build();
    }

    @Override
    public IapChannel channel() {
        return IapChannel.APPLE_IAP;
    }

    public boolean configured() {
        return configured;
    }

    @Override
    public StorePurchaseVerification verify(VerifyStorePurchaseCommand command) {
        if (!configured) {
            return StorePurchaseVerification.rejected("APPLE_IAP_NOT_CONFIGURED");
        }
        String transactionId = extractTransactionId(command);
        if (transactionId == null || transactionId.isBlank()) {
            return StorePurchaseVerification.rejected("APPLE_TRANSACTION_ID_MISSING");
        }
        String base = sandbox
                ? "https://api.storekit-sandbox.itunes.apple.com"
                : "https://api.storekit.itunes.apple.com";
        String url = base + "/inApps/v1/transactions/" + transactionId;
        try {
            String token = accessTokens.bearerToken();
            Request request = new Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer " + token)
                    .get()
                    .build();
            try (Response response = http.newCall(request).execute()) {
                String body = response.body() == null ? "" : response.body().string();
                if (!response.isSuccessful()) {
                    log.warn("[iap] Apple verify HTTP {} tx={}", response.code(), transactionId);
                    return StorePurchaseVerification.rejected("APPLE_VERIFY_HTTP_" + response.code());
                }
                JsonNode json = objectMapper.readTree(body);
                String signed = json.path("signedTransactionInfo").asText(null);
                if (signed == null) {
                    return StorePurchaseVerification.rejected("APPLE_SIGNED_PAYLOAD_MISSING");
                }
                JsonNode payload = decodeJwsPayload(signed);
                String bundleId = payload.path("bundleId").asText();
                if (!properties.getAppleBundleId().equals(bundleId)) {
                    return StorePurchaseVerification.rejected("APPLE_BUNDLE_MISMATCH");
                }
                String productId = payload.path("productId").asText();
                if (!productId.equals(command.storeProductId())) {
                    return StorePurchaseVerification.rejected("APPLE_PRODUCT_MISMATCH");
                }
                UUID appAccount = parseAppAccountToken(payload.path("appAccountToken").asText(null), command.userId());
                if (appAccount == null) {
                    return StorePurchaseVerification.rejected("APPLE_ACCOUNT_MAPPING");
                }
                String env = sandbox ? "TEST" : "LIVE";
                return new StorePurchaseVerification(
                        true, transactionId, null, appAccount, productId, env, null, payload);
            }
        } catch (IOException ex) {
            log.warn("[iap] Apple verify IO error", ex);
            return StorePurchaseVerification.rejected("APPLE_VERIFY_IO");
        }
    }

    private String extractTransactionId(VerifyStorePurchaseCommand command) {
        if (command.signedTransaction() != null && !command.signedTransaction().isBlank()) {
            JsonNode payload = decodeJwsPayload(command.signedTransaction());
            String tx = payload.path("transactionId").asText(null);
            if (tx != null) {
                return tx;
            }
        }
        if (command.purchaseToken() != null && !command.purchaseToken().isBlank()) {
            return command.purchaseToken().trim();
        }
        return null;
    }

  private JsonNode decodeJwsPayload(String jws) {
        try {
            String[] parts = jws.split("\\.");
            if (parts.length < 2) {
                return objectMapper.createObjectNode();
            }
            byte[] decoded = Base64.getUrlDecoder().decode(parts[1]);
            return objectMapper.readTree(decoded);
        } catch (Exception ex) {
            return objectMapper.createObjectNode();
        }
    }

    private static UUID parseAppAccountToken(String token, UUID expected) {
        if (token == null || token.isBlank()) {
            return expected;
        }
        try {
            UUID parsed = UUID.fromString(token.trim());
            return parsed.equals(expected) ? parsed : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}