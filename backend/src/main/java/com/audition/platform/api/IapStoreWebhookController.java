package com.audition.platform.api;

import com.audition.platform.application.iap.IapAppleNotificationService;
import com.audition.platform.application.iap.IapGoogleRtdnService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/payments/webhooks")
public class IapStoreWebhookController {

    private final IapGoogleRtdnService googleRtdn;
    private final IapAppleNotificationService apple;

    public IapStoreWebhookController(IapGoogleRtdnService googleRtdn, IapAppleNotificationService apple) {
        this.googleRtdn = googleRtdn;
        this.apple = apple;
    }

    /**
     * Pub/Sub push (RTDN). Status policy: {@code AUTH_INVALID} answers 401 so Pub/Sub treats it as a nack and retries
     * with backoff (a transient JWKS fetch problem or a not-yet-fixed audience must not silently drop refund/void
     * notifications). Everything else (IGNORED, PACKAGE_MISMATCH, PARSE_FAILED, handled refunds) stays 2xx: those are
     * permanent outcomes and a retry would only loop. The failure is also recorded in payment_error_logs.
     */
    @PostMapping("/GOOGLE_PLAY")
    public ResponseEntity<Map<String, Object>> googlePlay(
            @RequestBody String rawBody,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        Map<String, Object> result = googleRtdn.receivePubSubPush(rawBody, authorization);
        HttpStatus status = "AUTH_INVALID".equals(result.get("status")) ? HttpStatus.UNAUTHORIZED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result);
    }

    @PostMapping("/APPLE_IAP")
    public Map<String, Object> apple(@RequestBody String rawBody) {
        return apple.receive(rawBody);
    }
}