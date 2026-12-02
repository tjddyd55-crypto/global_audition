package com.audition.platform.domain.iap;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IapStoreReceiptRepository extends JpaRepository<IapStoreReceipt, UUID> {

    Optional<IapStoreReceipt> findByChannelAndStoreTransactionId(String channel, String storeTransactionId);

    Optional<IapStoreReceipt> findByPurchaseToken(String purchaseToken);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM IapStoreReceipt r WHERE r.channel = :channel AND r.storeTransactionId = :storeTransactionId")
    Optional<IapStoreReceipt> findByChannelAndStoreTransactionIdForUpdate(
            @Param("channel") String channel,
            @Param("storeTransactionId") String storeTransactionId);

    @Query("""
            SELECT r FROM IapStoreReceipt r
            WHERE r.channel = 'GOOGLE_PLAY'
              AND r.verificationStatus = 'VERIFIED'
              AND r.serverConsumeStatus IN ('PENDING', 'FAILED')
            ORDER BY r.updatedAt ASC
            """)
    List<IapStoreReceipt> findGoogleServerConsumeRetry(Pageable pageable);
}