package com.audition.platform.application.iap;

import com.audition.platform.domain.iap.IapStoreReceipt;
import com.audition.platform.domain.iap.IapStoreReceiptRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IapGoogleServerConsumeServiceTest {

    @Mock private IapStoreReceiptRepository receipts;
    @Mock private GooglePlayPurchaseConsumer consumer;

    @InjectMocks private IapGoogleServerConsumeService service;

    @Test
    void testTokenMarksSuccessWithoutPlayApi() {
        UUID id = UUID.randomUUID();
        IapStoreReceipt receipt = googleReceipt(id, IapTestPurchaseVerifier.TOKEN_PREFIX + "x");
        when(receipts.findById(id)).thenReturn(Optional.of(receipt));
        when(receipts.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertTrue(service.tryConsumeReceipt(id));
        assertEquals("SUCCESS", receipt.getServerConsumeStatus());
        verify(consumer, org.mockito.Mockito.never()).consumeProduct(any(), any());
    }

    @Test
    void alreadyConsumedFromApiMarksSuccess() {
        UUID id = UUID.randomUUID();
        IapStoreReceipt receipt = googleReceipt(id, "play-purchase-token");
        when(receipts.findById(id)).thenReturn(Optional.of(receipt));
        when(consumer.configured()).thenReturn(true);
        when(consumer.consumeProduct("sku", "play-purchase-token"))
                .thenReturn(GooglePlayPurchaseConsumer.ConsumeOutcome.ALREADY_CONSUMED);
        when(receipts.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertTrue(service.tryConsumeReceipt(id));
        assertEquals("SUCCESS", receipt.getServerConsumeStatus());
    }

    @Test
    void httpErrorLeavesFailedForRetry() {
        UUID id = UUID.randomUUID();
        IapStoreReceipt receipt = googleReceipt(id, "play-purchase-token");
        when(receipts.findById(id)).thenReturn(Optional.of(receipt));
        when(consumer.configured()).thenReturn(true);
        when(consumer.consumeProduct("sku", "play-purchase-token"))
                .thenReturn(GooglePlayPurchaseConsumer.ConsumeOutcome.HTTP_ERROR);
        when(receipts.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(false, service.tryConsumeReceipt(id));
        assertEquals("FAILED", receipt.getServerConsumeStatus());
        assertEquals(1, receipt.getServerConsumeAttempts());
    }

    private static IapStoreReceipt googleReceipt(UUID id, String token) {
        IapStoreReceipt receipt = new IapStoreReceipt();
        receipt.setId(id);
        receipt.setChannel(IapChannel.GOOGLE_PLAY.name());
        receipt.setStoreProductId("sku");
        receipt.setPurchaseToken(token);
        receipt.setVerificationStatus("VERIFIED");
        receipt.setServerConsumeStatus("PENDING");
        receipt.setStoreTransactionId("tx-" + id);
        receipt.setUserId(UUID.randomUUID());
        receipt.setCreditPackageId(UUID.randomUUID());
        receipt.setEnvironment("TEST");
        receipt.setConsumeStatus("PENDING");
        receipt.setCreatedAt(Instant.now());
        receipt.setUpdatedAt(Instant.now());
        return receipt;
    }
}