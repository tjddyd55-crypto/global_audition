package com.audition.platform.application.iap;

import com.audition.platform.application.credit.SuperAdminAuthHelper;
import com.audition.platform.domain.iap.IapStoreReceipt;
import com.audition.platform.domain.iap.IapStoreReceiptRepository;
import com.audition.platform.domain.payment.PaymentOrder;
import com.audition.platform.domain.payment.PaymentOrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class IapReprocessService {

    private final IapStoreReceiptRepository receipts;
    private final PaymentOrderRepository orders;
    private final IapPaymentService payments;
    private final IapGoogleServerConsumeService googleServerConsume;

    public IapReprocessService(
            IapStoreReceiptRepository receipts,
            PaymentOrderRepository orders,
            IapPaymentService payments,
            IapGoogleServerConsumeService googleServerConsume) {
        this.receipts = receipts;
        this.orders = orders;
        this.payments = payments;
        this.googleServerConsume = googleServerConsume;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> pendingConsumes() {
        SuperAdminAuthHelper.requireSuperAdmin();
        return receipts.findAll().stream()
                .filter(r -> "VERIFIED".equals(r.getVerificationStatus()))
                .filter(r -> clientConsumePending(r) || serverConsumePending(r))
                .limit(200)
                .map(this::receiptView)
                .toList();
    }

    private static boolean clientConsumePending(IapStoreReceipt r) {
        return "PENDING".equals(r.getConsumeStatus()) || "FAILED".equals(r.getConsumeStatus());
    }

    private static boolean serverConsumePending(IapStoreReceipt r) {
        return IapChannel.GOOGLE_PLAY.name().equals(r.getChannel())
                && ("PENDING".equals(r.getServerConsumeStatus()) || "FAILED".equals(r.getServerConsumeStatus()));
    }

    @Transactional
    public Map<String, Object> adminReverify(String orderNo) {
        SuperAdminAuthHelper.requireSuperAdmin();
        PaymentOrder order = orders.findByOrderNo(orderNo.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."));
        IapStoreReceipt receipt = receipts.findAll().stream()
                .filter(r -> order.getId().equals(r.getPaymentOrderId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "영수증을 찾을 수 없습니다."));
        if (receipt.getPurchaseToken() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PURCHASE_TOKEN_MISSING");
        }
        receipt.setReprocessAttempts(receipt.getReprocessAttempts() + 1);
        receipt.setLastReprocessAt(Instant.now());
        receipt.setUpdatedAt(Instant.now());
        receipts.save(receipt);
        Map<String, Object> verified = payments.verifyPurchase(
                order.getUserId(),
                order.getOrderNo(),
                IapChannel.parse(receipt.getChannel()),
                receipt.getStoreProductId(),
                receipt.getPurchaseToken(),
                null);
        Map<String, Object> body = new LinkedHashMap<>(verified);
        body.put("reprocessAttempts", receipt.getReprocessAttempts());
        if (IapChannel.GOOGLE_PLAY.name().equals(receipt.getChannel())) {
            boolean serverOk = googleServerConsume.tryConsumeReceipt(receipt.getId());
            body.put("serverConsumeRetried", true);
            body.put("serverConsumeSuccess", serverOk);
            receipts.findById(receipt.getId()).ifPresent(r -> body.put("serverConsumeStatus", r.getServerConsumeStatus()));
        }
        return body;
    }

    @Transactional
    public Map<String, Object> adminRetryServerConsume(UUID receiptId) {
        SuperAdminAuthHelper.requireSuperAdmin();
        IapStoreReceipt receipt = receipts.findById(receiptId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "영수증을 찾을 수 없습니다."));
        if (!IapChannel.GOOGLE_PLAY.name().equals(receipt.getChannel())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "GOOGLE_PLAY_ONLY");
        }
        boolean ok = googleServerConsume.tryConsumeReceipt(receiptId);
        IapStoreReceipt fresh = receipts.findById(receiptId).orElseThrow();
        return Map.of(
                "receiptId", receiptId.toString(),
                "serverConsumeStatus", fresh.getServerConsumeStatus(),
                "success", ok);
    }

    private Map<String, Object> receiptView(IapStoreReceipt receipt) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("receiptId", receipt.getId().toString());
        map.put("channel", receipt.getChannel());
        map.put("consumeStatus", receipt.getConsumeStatus());
        map.put("paymentOrderId", receipt.getPaymentOrderId() == null ? null : receipt.getPaymentOrderId().toString());
        map.put("storeTransactionId", receipt.getStoreTransactionId());
        map.put("reprocessAttempts", receipt.getReprocessAttempts());
        map.put("verifiedAt", receipt.getVerifiedAt());
        map.put("lastReprocessAt", receipt.getLastReprocessAt());
        map.put("serverConsumeStatus", receipt.getServerConsumeStatus());
        map.put("serverConsumeAttempts", receipt.getServerConsumeAttempts());
        map.put("serverConsumeLastError", receipt.getServerConsumeLastError());
        return map;
    }
}