package com.audition.platform.domain.payment;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CustomerPaymentLinkRepository extends JpaRepository<CustomerPaymentLink, UUID> {

    Optional<CustomerPaymentLink> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM CustomerPaymentLink l WHERE l.tokenHash = :tokenHash")
    Optional<CustomerPaymentLink> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM CustomerPaymentLink l WHERE l.id = :id")
    Optional<CustomerPaymentLink> findByIdForUpdate(@Param("id") UUID id);

    Page<CustomerPaymentLink> findByTargetUserIdOrderByCreatedAtDesc(UUID targetUserId, Pageable pageable);

    Page<CustomerPaymentLink> findAllByOrderByCreatedAtDesc(Pageable pageable);
}