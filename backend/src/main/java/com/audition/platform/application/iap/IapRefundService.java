package com.audition.platform.application.iap;

import com.audition.platform.application.credit.CreditService;
import com.audition.platform.application.credit.SuperAdminAuthHelper;
import com.audition.platform.application.payment.PaymentCatalogStore;
import com.audition.platform.domain.iap.IapRefundEvent;
import com.audition.platform.domain.iap.IapRefundEventRepository;
import com.audition.platform.domain.iap.IapStoreReceipt;
import com.audition.platform.domain.iap.IapStoreReceiptRepository;
import com.audition.platform.domain.payment.PaymentOrder;
import com.audition.platform.domain.payment.PaymentOrderRepository;
import com.audition.platform.domain.payment.PaymentOrderStatus;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class IapRefundService {

    private final IapRefundEventRepository refundEvents;
    private final IapStoreReceiptRepository receipts;
    private final PaymentOrderRepository orders;
    private final CreditService credits;
    private final IapSettlementRecorder settlement;
    private final IapAttributionBridge attribution;
    private final PaymentCatalogStore catalog;

    public IapRefundService(
            IapRefundEventRepository refundEvents,
            IapStoreReceiptRepository receipts,
            PaymentOrderRepository orders,
            CreditService credits,
            IapSettlementRecorder settlement,
            IapAttributionBridge attribution,
            PaymentCatalogStore catalog) {
        this.refundEvents = refundEvents;
        this.receipts = receipts;
        this.orders = orders;
        this.credits = credits;
        this.settlement = settlement;
        this.attribution = attribution;
        this.catalog = catalog;
    }

    @Transactional
    public Map<String, Object> processStoreRefund(StoreRefundCommand command) {
        String idempotencyKey = command.channel().name() + ":" + command.externalEventId();
        if (refundEvents.findByIdempotencyKey(idempotencyKey).isPresent()) {
            return Map.of("status", "DUPLICATE", "idempotencyKey", idempotencyKey);
        }
        if (refundEvents.findByChannelAndExternalEventId(command.channel().name(), command.externalEventId()).isPresent()) {
            return Map.of("status", "DUPLICATE", "idempotencyKey", idempotencyKey);
        }
        IapStoreReceipt receipt = resolveReceipt(command);
        if (receipt == null) {
            catalog.insertError(null, command.channel().name(), "IAP_REFUND_UNKNOWN_TOKEN",
                    "No matching receipt for refund event");
            saveOrphanRefundEvent(command);
            return Map.of("status", "UNKNOWN_RECEIPT", "recorded", true);
        }
        PaymentOrder order = orders.findById(receipt.getPaymentOrderId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND"));
        if (order.getStatus() != PaymentOrderStatus.PAID && order.getStatus() != PaymentOrderStatus.CANCELLED) {
            return Map.of("status", "ORDER_NOT_REFUNDABLE", "orderStatus", order.getStatus().name());
        }
        long requested = order.getCredits() + order.getBonusCredits();
        long issued = order.getCreditsIssued() == null ? requested : order.getCreditsIssued();
        long remainingCredits = Math.max(0, issued - order.getRefundedCredits());
        long revocable = Math.min(requested, remainingCredits);
        long unrecoverable = Math.max(0, requested - revocable);
        String creditRef = "IAP-REFUND-" + idempotencyKey;
        long revoked = 0;
        if (revocable > 0 && order.getStatus() == PaymentOrderStatus.PAID) {
            try {
                credits.refundLinkedCredits(
                        order.getUserId(), revocable, creditRef, command.eventType(), order.getEnvironment());
                revoked = revocable;
            } catch (ResponseStatusException ex) {
                if (ex.getStatusCode() != HttpStatus.CONFLICT) {
                    throw ex;
                }
                unrecoverable = requested;
                revoked = 0;
            }
        }
        long refundMinor = command.refundAmountMinor() != null
                ? command.refundAmountMinor()
                : order.getChargeAmountMinor() != null ? order.getChargeAmountMinor() : order.getAmount().longValue();
        if (revoked > 0) {
            order.setRefundedCredits(order.getRefundedCredits() + revoked);
            order.setRefundedMinor(order.getRefundedMinor() + refundMinor);
        }
        if (revoked == requested && order.getStatus() == PaymentOrderStatus.PAID) {
            order.setStatus(PaymentOrderStatus.CANCELLED);
            order.setFailReason("IAP_STORE_REFUND");
        }
        if (revoked > 0) {
            order.setUpdatedAt(Instant.now());
            orders.save(order);
        }
        try {
            settlement.applyRefundFinancials(order.getId(), refundMinor, command.storeFeeMinor(), command.taxMinor());
        } catch (Exception ex) {
            // settlement fact may not exist if purchase never finalized; still record event
        }
        boolean attributed = attribution.tryRecordRefund(
                order.getId(),
                Math.max(1, order.getAmount().longValue()),
                "IAP_" + command.eventType(),
                command.occurredAt());
        IapRefundEvent event = new IapRefundEvent();
        event.setChannel(command.channel().name());
        event.setExternalEventId(command.externalEventId());
        event.setIdempotencyKey(idempotencyKey);
        event.setReceiptId(receipt.getId());
        event.setPaymentOrderId(order.getId());
        event.setUserId(order.getUserId());
        event.setEventType(command.eventType());
        event.setCreditsRequested(requested);
        event.setCreditsRevoked(revoked);
        event.setCreditsUnrecoverable(unrecoverable);
        event.setRefundAmountMinor(refundMinor);
        event.setChargeCurrency(order.getChargeCurrency());
        event.setStoreFeeMinor(command.storeFeeMinor());
        event.setTaxMinor(command.taxMinor());
        event.setSettlementPhase(attributed ? "CONFIRMED" : "EXPECTED");
        if (unrecoverable > 0) {
            event.setSettlementNote(
                    "CREDITS_ALREADY_CONSUMED unrecoverable=" + unrecoverable + "; manual settlement review");
        }
        event.setAttributionRecorded(attributed);
        event.setStorePurchaseToken(command.purchaseToken());
        event.setStoreTransactionId(command.storeTransactionId());
        event.setOriginalTransactionId(command.originalTransactionId());
        event.setRawPayload(command.rawPayload());
        refundEvents.save(event);
        return Map.of(
                "status", "APPLIED",
                "creditsRevoked", revoked,
                "creditsUnrecoverable", unrecoverable,
                "orderNo", order.getOrderNo());
    }

    public void assertPurchaseNotRefunded(IapChannel channel, String purchaseToken, String storeTransactionId) {
        if (channel == null) {
            return;
        }
        String ch = channel.name();
        if (purchaseToken != null && !purchaseToken.isBlank()
                && refundEvents.existsByChannelAndStorePurchaseToken(ch, purchaseToken.trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "IAP_PURCHASE_REFUNDED");
        }
        if (storeTransactionId != null && !storeTransactionId.isBlank()
                && refundEvents.existsByChannelAndStoreTransactionId(ch, storeTransactionId.trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "IAP_PURCHASE_REFUNDED");
        }
        if (storeTransactionId != null && !storeTransactionId.isBlank()
                && refundEvents.existsByChannelAndOriginalTransactionId(ch, storeTransactionId.trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "IAP_PURCHASE_REFUNDED");
        }
    }

    @Transactional(readOnly = true)
    public java.util.List<Map<String, Object>> recentRefunds() {
        SuperAdminAuthHelper.requireSuperAdmin();
        return refundEvents.findTop100ByOrderByCreatedAtDesc().stream().map(row -> {
            java.util.Map<String, Object> view = new java.util.LinkedHashMap<>();
            view.put("id", row.getId().toString());
            view.put("channel", row.getChannel());
            view.put("eventType", row.getEventType());
            view.put("paymentOrderId", row.getPaymentOrderId() == null ? null : row.getPaymentOrderId().toString());
            view.put("creditsRevoked", row.getCreditsRevoked());
            view.put("creditsUnrecoverable", row.getCreditsUnrecoverable());
            view.put("refundAmountMinor", row.getRefundAmountMinor());
            view.put("settlementPhase", row.getSettlementPhase());
            view.put("createdAt", row.getCreatedAt());
            return view;
        }).toList();
    }

    private void saveOrphanRefundEvent(StoreRefundCommand command) {
        String idempotencyKey = command.channel().name() + ":" + command.externalEventId();
        if (refundEvents.findByIdempotencyKey(idempotencyKey).isPresent()) {
            return;
        }
        IapRefundEvent event = new IapRefundEvent();
        event.setChannel(command.channel().name());
        event.setExternalEventId(command.externalEventId());
        event.setIdempotencyKey(idempotencyKey);
        event.setEventType(command.eventType());
        event.setStorePurchaseToken(trim(command.purchaseToken()));
        event.setStoreTransactionId(trim(command.storeTransactionId()));
        event.setOriginalTransactionId(trim(command.originalTransactionId()));
        event.setProcessed(false);
        event.setSettlementPhase("EXPECTED");
        event.setSettlementNote("UNKNOWN_RECEIPT; block future verify until manual review");
        event.setRawPayload(command.rawPayload());
        refundEvents.save(event);
    }

    private IapStoreReceipt resolveReceipt(StoreRefundCommand command) {
        String channel = command.channel().name();
        if (command.purchaseToken() != null && !command.purchaseToken().isBlank()) {
            IapStoreReceipt hit = receipts.findByPurchaseToken(command.purchaseToken().trim()).orElse(null);
            if (hit != null) {
                return hit;
            }
        }
        if (command.storeTransactionId() != null && !command.storeTransactionId().isBlank()) {
            String txHint = command.storeTransactionId().trim();
            IapStoreReceipt hit = receipts.findByChannelAndStoreTransactionId(channel, txHint).orElse(null);
            if (hit != null) {
                return hit;
            }
            if (IapChannel.APPLE_IAP.name().equals(channel)) {
                hit = receipts.findByPurchaseToken(txHint).orElse(null);
                if (hit != null) {
                    return hit;
                }
            }
        }
        if (command.originalTransactionId() != null && !command.originalTransactionId().isBlank()) {
            return receipts
                    .findByChannelAndStoreTransactionId(channel, command.originalTransactionId().trim())
                    .orElse(null);
        }
        return null;
    }

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record StoreRefundCommand(
            IapChannel channel,
            String externalEventId,
            String eventType,
            String purchaseToken,
            String storeTransactionId,
            String originalTransactionId,
            Long refundAmountMinor,
            Long storeFeeMinor,
            Long taxMinor,
            Instant occurredAt,
            JsonNode rawPayload) {}
}