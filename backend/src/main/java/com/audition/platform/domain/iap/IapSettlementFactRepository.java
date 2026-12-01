package com.audition.platform.domain.iap;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface IapSettlementFactRepository extends JpaRepository<IapSettlementFact, UUID> {

    Optional<IapSettlementFact> findByPaymentOrderId(UUID paymentOrderId);
}