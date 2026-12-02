package com.audition.platform.application.iap;

import com.audition.platform.domain.iap.IapStoreReceipt;
import com.audition.platform.domain.iap.IapStoreReceiptRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class IapGoogleServerConsumeService {

    private static final Logger log = LoggerFactory.getLogger(IapGoogleServerConsumeService.class);

    private final IapStoreReceiptRepository receipts;
    private final GooglePlayPurchaseConsumer consumer;
    private final ObjectProvider<IapGoogleServerConsumeService> self;

    public IapGoogleServerConsumeService(
            IapStoreReceiptRepository receipts,
            GooglePlayPurchaseConsumer consumer,
            ObjectProvider<IapGoogleServerConsumeService> self) {
        this.receipts = receipts;
        this.consumer = consumer;
        this.self = self;
    }

    public void markGooglePendingAfterGrant(IapStoreReceipt receipt) {
        if (!IapChannel.GOOGLE_PLAY.name().equals(receipt.getChannel())) {
            receipt.setServerConsumeStatus("NOT_APPLICABLE");
            return;
        }
        receipt.setServerConsumeStatus("PENDING");
    }

    public void scheduleConsumeAfterCommit(UUID receiptId) {
        Runnable run = () -> self.getObject().tryConsumeReceipt(receiptId);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            run.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                run.run();
            }
        });
    }

    @Transactional
    public boolean tryConsumeReceipt(UUID receiptId) {
        IapStoreReceipt receipt = receipts.findById(receiptId).orElse(null);
        if (receipt == null) {
            return false;
        }
        if (!IapChannel.GOOGLE_PLAY.name().equals(receipt.getChannel())) {
            return true;
        }
        if ("SUCCESS".equals(receipt.getServerConsumeStatus())) {
            return true;
        }
        if (!"VERIFIED".equals(receipt.getVerificationStatus())) {
            return false;
        }
        String token = receipt.getPurchaseToken();
        if (token != null && token.startsWith(IapTestPurchaseVerifier.TOKEN_PREFIX)) {
            markSuccess(receipt, "TEST_TOKEN_NOOP");
            return true;
        }
        receipt.setServerConsumeAttempts(receipt.getServerConsumeAttempts() + 1);
        receipt.setUpdatedAt(Instant.now());
        if (!consumer.configured()) {
            markFailed(receipt, "GOOGLE_PLAY_NOT_CONFIGURED");
            return false;
        }
        GooglePlayPurchaseConsumer.ConsumeOutcome outcome =
                consumer.consumeProduct(receipt.getStoreProductId(), token);
        return switch (outcome) {
            case SUCCESS, ALREADY_CONSUMED -> {
                markSuccess(receipt, outcome.name());
                yield true;
            }
            case NOT_CONFIGURED -> {
                markFailed(receipt, outcome.name());
                yield false;
            }
            case HTTP_ERROR, IO_ERROR -> {
                markFailed(receipt, outcome.name());
                yield false;
            }
        };
    }

    @Transactional
    public int retryPendingBatch(int limit) {
        List<IapStoreReceipt> batch = receipts.findGoogleServerConsumeRetry(
                PageRequest.of(0, Math.min(limit, 100)));
        int ok = 0;
        for (IapStoreReceipt row : batch) {
            if (tryConsumeReceipt(row.getId())) {
                ok++;
            }
        }
        if (!batch.isEmpty()) {
            log.info("[iap] Google server consume retry batch size={} success={}", batch.size(), ok);
        }
        return ok;
    }

    private void markSuccess(IapStoreReceipt receipt, String detail) {
        receipt.setServerConsumeStatus("SUCCESS");
        receipt.setServerConsumeAt(Instant.now());
        receipt.setServerConsumeLastError(null);
        receipt.setUpdatedAt(Instant.now());
        receipts.save(receipt);
        log.debug("[iap] Google server consume SUCCESS receipt={} {}", receipt.getId(), detail);
    }

    private void markFailed(IapStoreReceipt receipt, String code) {
        receipt.setServerConsumeStatus("FAILED");
        receipt.setServerConsumeLastError(code);
        receipt.setUpdatedAt(Instant.now());
        receipts.save(receipt);
        log.warn("[iap] Google server consume FAILED receipt={} code={}", receipt.getId(), code);
    }
}