package com.audition.platform.domain.iap;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

public interface IapStoreReceiptRepository extends JpaRepository<IapStoreReceipt, UUID> {

    Optional<IapStoreReceipt> findByChannelAndStoreTransactionId(String channel, String storeTransactionId);

    Optional<IapStoreReceipt> findByPurchaseToken(String purchaseToken);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<IapStoreReceipt> findByChannelAndStoreTransactionIdForUpdate(String channel, String storeTransactionId);
}