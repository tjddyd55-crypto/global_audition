package com.audition.platform.application.iap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Service
@ConditionalOnProperty(name = "app.iap.voided-poll.enabled", havingValue = "true", matchIfMissing = false)
public class GooglePlayVoidedPurchasesService {

    private static final Logger log = LoggerFactory.getLogger(GooglePlayVoidedPurchasesService.class);

    private final GooglePlayAccessTokenProvider tokens;
    private final IapGuardProperties properties;
    private final IapRefundService refunds;
    private final ObjectMapper objectMapper;
    private final boolean configured;
    private final OkHttpClient http;

    public GooglePlayVoidedPurchasesService(
            GooglePlayAccessTokenProvider tokens,
            IapGuardProperties properties,
            IapRefundService refunds,
            ObjectMapper objectMapper,
            @Value("${GOOGLE_PLAY_SERVICE_ACCOUNT_JSON:}") String serviceAccountJson) {
        this.tokens = tokens;
        this.properties = properties;
        this.refunds = refunds;
        this.objectMapper = objectMapper;
        this.configured = serviceAccountJson != null && !serviceAccountJson.isBlank();
        this.http = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build();
    }

    @Scheduled(fixedDelayString = "${app.iap.voided-poll.delay-ms:300000}")
    public void poll() {
        if (!configured) {
            return;
        }
        String packageName = properties.getAndroidPackageName();
        String url = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/"
                + packageName + "/purchases/voidedpurchases";
        try {
            String token = tokens.accessToken();
            Request request = new Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer " + token)
                    .get()
                    .build();
            try (Response response = http.newCall(request).execute()) {
                String body = response.body() == null ? "" : response.body().string();
                if (!response.isSuccessful()) {
                    log.warn("[iap] voided poll HTTP {}", response.code());
                    return;
                }
                JsonNode root = objectMapper.readTree(body);
                for (JsonNode item : root.path("voidedPurchases")) {
                    String purchaseToken = item.path("purchaseToken").asText();
                    String orderId = item.path("orderId").asText(purchaseToken);
                    String id = "VOIDED-POLL-" + orderId;
                    refunds.processStoreRefund(new IapRefundService.StoreRefundCommand(
                            IapChannel.GOOGLE_PLAY,
                            id,
                            "VOIDED_POLL",
                            purchaseToken,
                            orderId,
                            null,
                            null,
                            null,
                            null,
                            Instant.now(),
                            item));
                }
            }
        } catch (IOException ex) {
            log.warn("[iap] voided poll failed", ex);
        }
    }
}