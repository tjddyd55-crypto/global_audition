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

@Service
public class IapReprocessService {

    private final IapStoreReceiptRepository receipts;
    private final PaymentOrderRepository orders;
    private final IapPaymentService payments;

    public IapReprocessService(
            IapStoreReceiptRepository receipts, PaymentOrderRepository orders, IapPaymentService payments) {
        this.receipts = receipts;
        this.orders = orders;
        this.payments = payments;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> pendingConsumes() {
        SuperAdminAuthHelper.requireSuperAdmin();
        return receipts.findAll().stream()
                .filter(r -> "VERIFIED".equals(r.getVerificationStatus()))
                .filter(r -> "PENDING".equals(r.getConsumeStatus()) || "FAILED".equals(r.getConsumeStatus()))
                .limit(200)
                .map(this::receiptView)
                .toList();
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
        return body;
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
        return map;
    }
}