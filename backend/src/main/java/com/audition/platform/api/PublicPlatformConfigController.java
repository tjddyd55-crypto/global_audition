package com.audition.platform.api;

import com.audition.platform.application.media.VideoProviderPolicy;
import com.audition.platform.application.payment.CustomerPaymentLinkFeature;
import com.audition.platform.application.social.SocialLoginProperties;
import com.audition.platform.infra.LegalOperatorProperties;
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
    private final LegalOperatorProperties legalOperator;
    private final SocialLoginProperties socialLogin;

    public PublicPlatformConfigController(
            VideoProviderPolicy videoProviderPolicy,
            CustomerPaymentLinkFeature customerPaymentLinkFeature,
            LegalOperatorProperties legalOperator,
            SocialLoginProperties socialLogin) {
        this.videoProviderPolicy = videoProviderPolicy;
        this.customerPaymentLinkFeature = customerPaymentLinkFeature;
        this.legalOperator = legalOperator;
        this.socialLogin = socialLogin;
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("videoBilibiliEnabled", videoProviderPolicy.bilibiliEnabled());
        out.put("customerPaymentLinkEnabled", customerPaymentLinkFeature.operational());
        out.put("legal", legalOperator.toPublicMap());
        out.put("socialLogin", Map.of(
                "googleEnabled", socialLogin.googleEnabled(),
                "appleEnabled", socialLogin.appleEnabled(),
                "facebookEnabled", socialLogin.facebookEnabled(),
                "googleClientIds", socialLogin.googleClientIdList(),
                "appleClientIds", socialLogin.appleClientIdList(),
                "facebookAppId", socialLogin.facebookEnabled() ? socialLogin.facebookAppId() : ""));
        return out;
    }
}