package com.audition.platform.api;

import com.audition.platform.application.iap.IapChannel;
import com.audition.platform.application.iap.IapPaymentService;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/iap")
public class IapPaymentController {

    private final IapPaymentService iapPaymentService;

    public IapPaymentController(IapPaymentService iapPaymentService) {
        this.iapPaymentService = iapPaymentService;
    }

    @GetMapping("/public/runtime")
    public Map<String, Object> runtime() {
        return iapPaymentService.publicRuntime();
    }

    @GetMapping("/runtime")
    public Map<String, Object> signedInRuntime() {
        return iapPaymentService.runtimeForUser(requireUser());
    }

    @GetMapping("/catalog")
    public List<Map<String, Object>> catalog(@RequestParam String channel) {
        return iapPaymentService.catalog(IapChannel.parse(channel));
    }

    @PostMapping("/orders")
    public Map<String, Object> create(@RequestBody CreateIapOrderRequest body) {
        return iapPaymentService.createOrder(requireUser(), body.packageId(), IapChannel.parse(body.channel()));
    }

    @PostMapping("/verify")
    public Map<String, Object> verify(@RequestBody VerifyIapPurchaseRequest body) {
        return iapPaymentService.verifyPurchase(
                requireUser(),
                body.orderNo(),
                IapChannel.parse(body.channel()),
                body.storeProductId(),
                body.purchaseToken(),
                body.signedTransaction());
    }

    @PostMapping("/consume-ack")
    public Map<String, Object> consumeAck(@RequestBody ConsumeAckRequest body) {
        return iapPaymentService.acknowledgeConsume(requireUser(), body.receiptId(), body.success());
    }

    private static UUID requireUser() {
        UUID userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        return userId;
    }

    public record CreateIapOrderRequest(UUID packageId, String channel) {}

    public record VerifyIapPurchaseRequest(
            String orderNo,
            String channel,
            String storeProductId,
            String purchaseToken,
            String signedTransaction) {}

    public record ConsumeAckRequest(UUID receiptId, boolean success) {}
}