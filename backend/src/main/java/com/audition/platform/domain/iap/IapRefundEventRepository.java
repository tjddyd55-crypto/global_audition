package com.audition.platform.domain.iap;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IapRefundEventRepository extends JpaRepository<IapRefundEvent, UUID> {

    Optional<IapRefundEvent> findByIdempotencyKey(String idempotencyKey);

    Optional<IapRefundEvent> findByChannelAndExternalEventId(String channel, String externalEventId);

    List<IapRefundEvent> findTop100ByOrderByCreatedAtDesc();

    boolean existsByChannelAndStorePurchaseToken(String channel, String storePurchaseToken);

    boolean existsByChannelAndStoreTransactionId(String channel, String storeTransactionId);

    boolean existsByChannelAndOriginalTransactionId(String channel, String originalTransactionId);
}