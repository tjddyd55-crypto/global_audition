package com.audition.platform.api;

import com.audition.platform.application.applications.ApplicationWithdrawalService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** 오디션 상세·지원 화면의 철회/환불 사전 안내용. 마감일은 서버가 오디션 시간대로 계산한다. */
@RestController
public class PublicAuditionWithdrawalPolicyController {
    private final ApplicationWithdrawalService service;

    public PublicAuditionWithdrawalPolicyController(ApplicationWithdrawalService service) {
        this.service = service;
    }

    @GetMapping("/api/public/auditions/{id}/withdrawal-policy")
    public ApplicationWithdrawalService.PublicPolicy policy(@PathVariable UUID id) {
        return service.publicPolicy(id);
    }
}
