package com.audition.platform.api;

import com.audition.platform.application.payment.CustomerPaymentLinkService;
import com.audition.platform.infra.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/customer-payment-links/c")
public class CustomerPaymentLinkPublicController {

    private final CustomerPaymentLinkService service;

    public CustomerPaymentLinkPublicController(CustomerPaymentLinkService service) {
        this.service = service;
    }

    @GetMapping("/{token}/bootstrap")
    public Map<String, Object> bootstrap(@PathVariable String token, HttpServletRequest request) {
        return service.publicBootstrap(token, clientKey(request));
    }

    @GetMapping("/{token}/session")
    public Map<String, Object> session(@PathVariable String token, HttpServletRequest request) {
        return service.sessionContext(token, SecurityUtils.getCurrentUserId(), clientKey(request));
    }

    @PostMapping("/{token}/orders")
    public Map<String, Object> createOrder(@PathVariable String token, @RequestBody CreateOrderBody body) {
        UUID userId = requireUser();
        return service.startPayment(
                token,
                userId,
                body.packageId(),
                body.paymentCountry(),
                body.providerId(),
                body.methodCode(),
                body.idempotencyKey());
    }

    @PostMapping("/{token}/orders/{orderNo}/confirm")
    public Map<String, Object> confirm(
            @PathVariable String token, @PathVariable String orderNo, @RequestBody ConfirmBody body) {
        return service.confirmPayment(
                token,
                requireUser(),
                orderNo,
                body.scenario(),
                body.chargeAmountMinor(),
                body.paymentKey());
    }

    @PostMapping("/{token}/orders/{orderNo}/cancel")
    public Map<String, Object> cancel(@PathVariable String token, @PathVariable String orderNo) {
        return service.cancelPayment(token, requireUser(), orderNo);
    }

    private static UUID requireUser() {
        UUID userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "LOGIN_REQUIRED");
        }
        return userId;
    }

    private static String clientKey(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }

    public record CreateOrderBody(
            UUID packageId,
            String paymentCountry,
            String providerId,
            String methodCode,
            String idempotencyKey) {
    }

    public record ConfirmBody(String scenario, Long chargeAmountMinor, String paymentKey) {
    }
}