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
 * App Store Server API transaction lookup. StoreKit 2 signed transactions are verified server-side via Apple API.
 */
@Component
public class AppleStorePurchaseVerifier implements StorePurchaseVerifier {

    private static final Logger log = LoggerFactory.getLogger(AppleStorePurchaseVerifier.class);

    private final IapGuardProperties properties;
    private final AppleStoreAccessTokenProvider accessTokens;
    private final ObjectMapper objectMapper;
    private final IapAppleJwsVerifier appleJwsVerifier;
    private final IapAppleJwsPayloadDecoder jwsDecoder;
    private final OkHttpClient http;
    private final boolean configured;
    private final boolean sandbox;

    static final String PRODUCTION_BASE = "https://api.storekit.itunes.apple.com";
    static final String SANDBOX_BASE = "https://api.storekit-sandbox.itunes.apple.com";
    /** App Store Server API: transaction id not found in this environment. */
    static final String TRANSACTION_ID_NOT_FOUND = "4040010";

    private final String productionBase;
    private final String sandboxBase;

    @org.springframework.beans.factory.annotation.Autowired
    public AppleStorePurchaseVerifier(
            IapGuardProperties properties,
            AppleStoreAccessTokenProvider accessTokens,
            ObjectMapper objectMapper,
            IapAppleJwsVerifier appleJwsVerifier,
            IapAppleJwsPayloadDecoder jwsDecoder,
            @Value("${APPLE_IAP_KEY_ID:}") String keyId,
            @Value("${APPLE_IAP_ISSUER_ID:}") String issuerId,
            @Value("${APPLE_IAP_PRIVATE_KEY:}") String privateKey,
            @Value("${APPLE_IAP_SANDBOX:false}") boolean sandboxOnly) {
        this(properties, accessTokens, objectMapper, appleJwsVerifier, jwsDecoder, keyId, issuerId, privateKey,
                sandboxOnly, PRODUCTION_BASE, SANDBOX_BASE);
    }

    AppleStorePurchaseVerifier(
            IapGuardProperties properties,
            AppleStoreAccessTokenProvider accessTokens,
            ObjectMapper objectMapper,
            IapAppleJwsVerifier appleJwsVerifier,
            IapAppleJwsPayloadDecoder jwsDecoder,
            String keyId,
            String issuerId,
            String privateKey,
            boolean sandboxOnly,
            String productionBase,
            String sandboxBase) {
        this.properties = properties;
        this.accessTokens = accessTokens;
        this.objectMapper = objectMapper;
        this.appleJwsVerifier = appleJwsVerifier;
        this.jwsDecoder = jwsDecoder;
        this.sandbox = sandboxOnly;
        this.productionBase = productionBase;
        this.sandboxBase = sandboxBase;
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

    /**
     * Apple's documented lookup order: production App Store Server API first, then sandbox when production answers
     * 404 / {@value #TRANSACTION_ID_NOT_FOUND} (or 401 before the app is released). The ledger environment comes from the signed transaction
     * ({@code Sandbox} → TEST, {@code Production} → LIVE); whether that environment may grant credits is decided by
     * {@link IapEnvironmentGuard#storeEnvironmentAccepted}. {@code APPLE_IAP_SANDBOX=true} restricts lookups to
     * sandbox only (non-production deployments).
     */
    @Override
    public StorePurchaseVerification verify(VerifyStorePurchaseCommand command) {
        if (!configured) {
            return StorePurchaseVerification.rejected("APPLE_IAP_NOT_CONFIGURED");
        }
        String transactionId = extractTransactionId(command);
        if (transactionId == null || transactionId.isBlank()) {
            return StorePurchaseVerification.rejected("APPLE_TRANSACTION_ID_MISSING");
        }
        try {
            String token = accessTokens.bearerToken();
            Lookup lookup;
            if (sandbox) {
                lookup = lookup(sandboxBase, transactionId, token);
            } else {
                lookup = lookup(productionBase, transactionId, token);
                if (lookup.notFound()) {
                    lookup = lookup(sandboxBase, transactionId, token);
                }
            }
            if (!lookup.ok()) {
                log.warn("[iap] Apple verify HTTP {} tx={}", lookup.status(), transactionId);
                return StorePurchaseVerification.rejected("APPLE_VERIFY_HTTP_" + lookup.status());
            }
            JsonNode json = objectMapper.readTree(lookup.body());
            String signed = json.path("signedTransactionInfo").asText(null);
            if (signed == null) {
                return StorePurchaseVerification.rejected("APPLE_SIGNED_PAYLOAD_MISSING");
            }
            if (!appleJwsVerifier.verify(signed)) {
                return StorePurchaseVerification.rejected("APPLE_JWS_INVALID");
            }
            JsonNode payload = jwsDecoder.decodePayload(signed);
            String bundleId = payload.path("bundleId").asText();
            if (!properties.getAppleBundleId().equals(bundleId)) {
                return StorePurchaseVerification.rejected("APPLE_BUNDLE_MISMATCH");
            }
            String productId = payload.path("productId").asText();
            if (!productId.equals(command.storeProductId())) {
                return StorePurchaseVerification.rejected("APPLE_PRODUCT_MISMATCH");
            }
            String env = ledgerEnvironment(payload.path("environment").asText(""));
            if (env == null) {
                return StorePurchaseVerification.rejected("APPLE_ENVIRONMENT_UNKNOWN");
            }
            if (!env.equals(lookup.environment())) {
                return StorePurchaseVerification.rejected("APPLE_ENVIRONMENT_MISMATCH");
            }
            if (payload.hasNonNull("revocationDate")) {
                return StorePurchaseVerification.rejected("APPLE_TRANSACTION_REVOKED");
            }
            UUID appAccount = parseAppAccountToken(payload.path("appAccountToken").asText(null), command.userId());
            if (appAccount == null) {
                return StorePurchaseVerification.rejected("APPLE_ACCOUNT_MAPPING");
            }
            return new StorePurchaseVerification(
                    true, transactionId, null, appAccount, productId, env, null, payload);
        } catch (IOException ex) {
            log.warn("[iap] Apple verify IO error", ex);
            return StorePurchaseVerification.rejected("APPLE_VERIFY_IO");
        }
    }

    static String ledgerEnvironment(String appleEnvironment) {
        if ("Production".equals(appleEnvironment)) {
            return IapEnvironmentGuard.ENV_LIVE;
        }
        if ("Sandbox".equals(appleEnvironment)) {
            return IapEnvironmentGuard.ENV_TEST;
        }
        return null;
    }

    private record Lookup(int status, String body, String environment, boolean notFound) {
        boolean ok() {
            return status >= 200 && status < 300;
        }
    }

    private Lookup lookup(String base, String transactionId, String token) throws IOException {
        String env = base.equals(sandboxBase) ? IapEnvironmentGuard.ENV_TEST : IapEnvironmentGuard.ENV_LIVE;
        Request request = new Request.Builder()
                .url(base + "/inApps/v1/transactions/" + transactionId)
                .header("Authorization", "Bearer " + token)
                .get()
                .build();
        try (Response response = http.newCall(request).execute()) {
            String body = response.body() == null ? "" : response.body().string();
            // 404/4040010: transaction lives in the other environment (Apple's documented fallback signal).
            // 401 from production: Apple rejects production lookups until the app is released on the App Store,
            // which is exactly when App Review sandbox purchases arrive. The sandbox answer is still JWS-verified
            // and can only ever be recorded as TEST.
            boolean notFound = (response.code() == 404 && isTransactionNotFound(body))
                    || (response.code() == 401 && !env.equals(IapEnvironmentGuard.ENV_TEST));
            return new Lookup(response.code(), body, env, notFound);
        }
    }

    private boolean isTransactionNotFound(String body) {
        try {
            return TRANSACTION_ID_NOT_FOUND.equals(objectMapper.readTree(body).path("errorCode").asText(""));
        } catch (IOException ex) {
            return false;
        }
    }

    private String extractTransactionId(VerifyStorePurchaseCommand command) {
        if (command.signedTransaction() != null && !command.signedTransaction().isBlank()) {
            if (!appleJwsVerifier.verify(command.signedTransaction())) {
                return null;
            }
            JsonNode payload = jwsDecoder.decodePayload(command.signedTransaction());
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

    private static UUID parseAppAccountToken(String token, UUID expected) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            UUID parsed = UUID.fromString(token.trim());
            return parsed.equals(expected) ? parsed : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}