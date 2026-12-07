package com.audition.platform.api;

import com.audition.platform.application.applications.ApplicationEligibilityService;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** 지원 전 자격(나이·출생연도) 확인. 지원 버튼을 누르기 전에 화면에서 먼저 안내한다. */
@RestController
@RequestMapping("/api/me")
public class MeApplicationEligibilityController {
    private final ApplicationEligibilityService eligibility;

    public MeApplicationEligibilityController(ApplicationEligibilityService eligibility) {
        this.eligibility = eligibility;
    }

    @GetMapping("/auditions/{id}/eligibility")
    public ApplicationEligibilityService.View eligibility(@PathVariable UUID id) {
        return eligibility.forUser(id, SecurityUtils.getCurrentUserId());
    }
}
