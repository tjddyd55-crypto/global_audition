package com.audition.platform.application.payment;

import com.audition.platform.application.credit.CreditTransactionType;
import com.audition.platform.domain.credit.CreditTransactionRepository;
import com.audition.platform.domain.payment.CustomerPaymentLink;
import com.audition.platform.domain.payment.CustomerPaymentLinkRepository;
import com.audition.platform.domain.payment.CustomerPaymentLinkStatus;
import com.audition.platform.domain.payment.PaymentOrder;
import com.audition.platform.domain.payment.PaymentOrderRepository;
import com.audition.platform.domain.payment.PaymentOrderStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Component
public class CustomerPaymentLinkLifecycle {

    private final CustomerPaymentLinkRepository links;
    private final PaymentOrderRepository orders;
    private final CreditTransactionRepository transactions;

    public CustomerPaymentLinkLifecycle(
            CustomerPaymentLinkRepository links,
            PaymentOrderRepository orders,
            CreditTransactionRepository transactions) {
        this.links = links;
        this.orders = orders;
        this.transactions = transactions;
    }

    @Transactional
    public void afterOrderOutcome(PaymentOrder order) {
        UUID linkId = order.getCustomerPaymentLinkId();
        if (linkId == null) {
            return;
        }
        CustomerPaymentLink link = links.findByIdForUpdate(linkId).orElse(null);
        if (link == null) {
            return;
        }
        if (order.getStatus() == PaymentOrderStatus.PAID) {
            boolean credited = transactions.existsByUserIdAndTypeAndReferenceId(
                    order.getUserId(), CreditTransactionType.CHARGE, order.getOrderNo());
            if (!credited) {
                return;
            }
            link.setSuccessfulPaymentCount(link.getSuccessfulPaymentCount() + 1);
            link.setActiveOrderNo(null);
            if (link.getSuccessfulPaymentCount() >= link.getMaxSuccessfulPayments()) {
                link.setLinkStatus(CustomerPaymentLinkStatus.USED);
            } else if (Instant.now().isAfter(link.getExpiresAt())) {
                link.setLinkStatus(CustomerPaymentLinkStatus.EXPIRED);
            } else {
                link.setLinkStatus(CustomerPaymentLinkStatus.ISSUED);
            }
            link.setUpdatedAt(Instant.now());
            links.save(link);
            return;
        }
        if (order.getStatus() == PaymentOrderStatus.FAILED
                || order.getStatus() == PaymentOrderStatus.CANCELLED) {
            if (order.getOrderNo().equals(link.getActiveOrderNo())) {
                link.setActiveOrderNo(null);
                if (link.getLinkStatus() == CustomerPaymentLinkStatus.IN_PROGRESS) {
                    link.setLinkStatus(expired(link) ? CustomerPaymentLinkStatus.EXPIRED : CustomerPaymentLinkStatus.ISSUED);
                }
                link.setUpdatedAt(Instant.now());
                links.save(link);
            }
        }
    }

  boolean expired(CustomerPaymentLink link) {
        return Instant.now().isAfter(link.getExpiresAt());
    }

    @Transactional
    public void markExpiredIfNeeded(CustomerPaymentLink link) {
        if (link.getLinkStatus() == CustomerPaymentLinkStatus.REVOKED
                || link.getLinkStatus() == CustomerPaymentLinkStatus.USED) {
            return;
        }
        if (link.getLinkStatus() == CustomerPaymentLinkStatus.IN_PROGRESS && link.getActiveOrderNo() != null) {
            PaymentOrder active = orders.findByOrderNo(link.getActiveOrderNo()).orElse(null);
            if (active != null
                    && (active.getStatus() == PaymentOrderStatus.READY || active.getStatus() == PaymentOrderStatus.CREATED)) {
                return;
            }
        }
        if (Instant.now().isAfter(link.getExpiresAt())) {
            link.setLinkStatus(CustomerPaymentLinkStatus.EXPIRED);
            link.setActiveOrderNo(null);
            link.setUpdatedAt(Instant.now());
            links.save(link);
        }
    }
}