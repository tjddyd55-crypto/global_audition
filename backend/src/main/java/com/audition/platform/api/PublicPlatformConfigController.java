package com.audition.platform.api;

import com.audition.platform.application.media.VideoProviderPolicy;
import com.audition.platform.application.payment.CustomerPaymentLinkFeature;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicPlatformConfigController {

    private final VideoProviderPolicy videoProviderPolicy;
    private final CustomerPaymentLinkFeature customerPaymentLinkFeature;

    public PublicPlatformConfigController(
            VideoProviderPolicy videoProviderPolicy, CustomerPaymentLinkFeature customerPaymentLinkFeature) {
        this.videoProviderPolicy = videoProviderPolicy;
        this.customerPaymentLinkFeature = customerPaymentLinkFeature;
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("videoBilibiliEnabled", videoProviderPolicy.bilibiliEnabled());
        out.put("customerPaymentLinkEnabled", customerPaymentLinkFeature.operational());
        return out;
    }
}