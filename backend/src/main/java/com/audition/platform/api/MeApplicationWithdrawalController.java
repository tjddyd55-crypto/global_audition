package com.audition.platform.api;

import com.audition.platform.application.applications.ApplicationWithdrawalService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** 지원자 본인 철회. 반환 여부는 서버가 모집 마감일(오디션 시간대, 당일 포함)로 판정한다. */
@RestController
@RequestMapping("/api/me/applications/{id}/withdrawal")
public class MeApplicationWithdrawalController {
    private final ApplicationWithdrawalService service;

    public MeApplicationWithdrawalController(ApplicationWithdrawalService service) {
        this.service = service;
    }

    @GetMapping
    public ApplicationWithdrawalService.Preview preview(@PathVariable UUID id) {
        return service.preview(id);
    }

    @PostMapping
    public ApplicationWithdrawalService.Result withdraw(@PathVariable UUID id) {
        return service.withdraw(id);
    }
}
