package com.audition.platform.application.iap;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Calls Android Publisher {@code purchases.products.consume} so unconsumed purchases do not auto-refund.
 */
@Component
public class GooglePlayPurchaseConsumer {

    private static final Logger log = LoggerFactory.getLogger(GooglePlayPurchaseConsumer.class);
    private static final MediaType EMPTY = MediaType.get("application/json; charset=utf-8");

    public enum ConsumeOutcome {
        SUCCESS,
        ALREADY_CONSUMED,
        NOT_CONFIGURED,
        HTTP_ERROR,
        IO_ERROR
    }

    private final IapGuardProperties properties;
    private final GooglePlayAccessTokenProvider accessTokens;
    private final GooglePlayPurchaseVerifier verifier;
    private final OkHttpClient http;
    private final boolean configured;

    public GooglePlayPurchaseConsumer(
            IapGuardProperties properties,
            GooglePlayAccessTokenProvider accessTokens,
            GooglePlayPurchaseVerifier verifier,
            @Value("${GOOGLE_PLAY_SERVICE_ACCOUNT_JSON:}") String serviceAccountJson) {
        this.properties = properties;
        this.accessTokens = accessTokens;
        this.verifier = verifier;
        this.configured = serviceAccountJson != null && !serviceAccountJson.isBlank();
        this.http = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build();
    }

    public boolean configured() {
        return configured;
    }

    public ConsumeOutcome consumeProduct(String productId, String purchaseToken) {
        if (!configured) {
            return ConsumeOutcome.NOT_CONFIGURED;
        }
        if (productId == null || productId.isBlank() || purchaseToken == null || purchaseToken.isBlank()) {
            return ConsumeOutcome.HTTP_ERROR;
        }
        GooglePlayPurchaseVerifier.PlayPurchaseSnapshot snap =
                verifier.fetchPurchaseSnapshot(productId, purchaseToken);
        if (snap.ok() && snap.consumptionState() == 1) {
            return ConsumeOutcome.ALREADY_CONSUMED;
        }
        String packageName = properties.getAndroidPackageName();
        String url = productConsumeUrl(packageName, productId, purchaseToken);
        try {
            String accessToken = accessTokens.accessToken();
            Request request = new Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer " + accessToken)
                    .post(RequestBody.create(new byte[0], EMPTY))
                    .build();
            try (Response response = http.newCall(request).execute()) {
                if (response.isSuccessful() || response.code() == 204) {
                    return ConsumeOutcome.SUCCESS;
                }
                String body = response.body() == null ? "" : response.body().string();
                log.warn("[iap] Google consume HTTP {} product={} body={}", response.code(), productId, body);
                if (response.code() == 400 && body.contains("already")) {
                    return ConsumeOutcome.ALREADY_CONSUMED;
                }
                if (response.code() == 410) {
                    return ConsumeOutcome.ALREADY_CONSUMED;
                }
                return ConsumeOutcome.HTTP_ERROR;
            }
        } catch (IOException ex) {
            log.warn("[iap] Google consume IO error product={}", productId, ex);
            return ConsumeOutcome.IO_ERROR;
        }
    }

    static String productConsumeUrl(String packageName, String productId, String token) {
        return GooglePlayPurchaseVerifier.productPurchaseUrl(packageName, productId, token) + ":consume";
    }
}