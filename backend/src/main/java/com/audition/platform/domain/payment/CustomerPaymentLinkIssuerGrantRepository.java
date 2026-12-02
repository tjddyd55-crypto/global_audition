package com.audition.platform.domain.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CustomerPaymentLinkIssuerGrantRepository extends JpaRepository<CustomerPaymentLinkIssuerGrant, UUID> {
}