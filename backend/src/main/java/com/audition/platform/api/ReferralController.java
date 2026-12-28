package com.audition.platform.api;

import com.audition.platform.application.referral.ReferralService;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/me/referrals")
public class ReferralController {

    private final ReferralService referrals;

    public ReferralController(ReferralService referrals) {
        this.referrals = referrals;
    }

    @GetMapping
    public ReferralService.Dashboard dashboard() {
        return referrals.dashboard(member());
    }

    @PostMapping("/code")
    public ReferralService.Dashboard issueCode() {
        referrals.myCode(member());
        return referrals.dashboard(member());
    }

    private static UUID member() {
        UUID id = SecurityUtils.getCurrentUserId();
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
        }
        return id;
    }
}
