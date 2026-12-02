package com.audition.platform.domain.credit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface CreditTransactionRepository extends JpaRepository<CreditTransaction, UUID>,
        JpaSpecificationExecutor<CreditTransaction> {

    Page<CreditTransaction> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    boolean existsByUserIdAndTypeAndReferenceId(UUID userId, String type, String referenceId);

    boolean existsByUserIdAndTypeAndReason(UUID userId, String type, String reason);

    boolean existsByUserIdAndTypeAndCreatedAtAfter(UUID userId, String type, java.time.Instant createdAt);

    Optional<CreditTransaction> findFirstByUserIdAndTypeAndReasonAndReferenceId(
            UUID userId, String type, String reason, String referenceId);
}
