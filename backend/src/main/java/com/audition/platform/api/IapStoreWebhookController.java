package com.audition.platform.api;

import com.audition.platform.application.iap.IapAppleNotificationService;
import com.audition.platform.application.iap.IapGoogleRtdnService;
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

    @PostMapping("/GOOGLE_PLAY")
    public Map<String, Object> googlePlay(
            @RequestBody String rawBody,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return googleRtdn.receivePubSubPush(rawBody, authorization);
    }

    @PostMapping("/APPLE_IAP")
    public Map<String, Object> apple(@RequestBody String rawBody) {
        return apple.receive(rawBody);
    }
}