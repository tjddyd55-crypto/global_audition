package com.audition.platform.application.iap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "app.iap.google-server-consume-retry.enabled", havingValue = "true", matchIfMissing = true)
public class GooglePlayServerConsumeRetryScheduler {

    private final IapGoogleServerConsumeService serverConsume;

    @Value("${app.iap.google-server-consume-retry.batch-size:25}")
    private int batchSize;

    public GooglePlayServerConsumeRetryScheduler(IapGoogleServerConsumeService serverConsume) {
        this.serverConsume = serverConsume;
    }

    @Scheduled(fixedDelayString = "${app.iap.google-server-consume-retry.delay-ms:120000}")
    public void retryFailedConsumes() {
        serverConsume.retryPendingBatch(batchSize);
    }
}