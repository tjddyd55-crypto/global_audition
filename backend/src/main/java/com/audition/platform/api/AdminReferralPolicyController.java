package com.audition.platform.api;

import com.audition.platform.application.credit.SuperAdminAuthHelper;
import com.audition.platform.application.referral.ReferralService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/referral-policy")
public class AdminReferralPolicyController {

    private final ReferralService referrals;

    public AdminReferralPolicyController(ReferralService referrals) {
        this.referrals = referrals;
    }

    public record PatchRequest(
            boolean enabled,
            @NotBlank String ledger,
            @Min(1) @Max(1_000_000) long rewardAmount,
            @Min(1) @Max(1000) int perUserCap,
            @NotBlank String milestone
    ) {}

    @GetMapping
    public ReferralService.Policy get() {
        SuperAdminAuthHelper.requireSuperAdmin();
        return referrals.policy();
    }

    @PatchMapping
    public ReferralService.Policy patch(@Valid @RequestBody PatchRequest request) {
        return referrals.updatePolicy(
                request.enabled(), request.ledger(), request.rewardAmount(),
                request.perUserCap(), request.milestone());
    }
}
