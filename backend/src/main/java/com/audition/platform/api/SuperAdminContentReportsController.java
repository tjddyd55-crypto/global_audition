package com.audition.platform.api;

import com.audition.platform.application.safety.ContentSafetyService;
import com.audition.platform.application.safety.ContentSafetyStore;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 본사 슈퍼관리자 UGC 신고 처리 큐 */
@RestController
@RequestMapping("/api/admin/content-reports")
public class SuperAdminContentReportsController {

    private final ContentSafetyService safety;

    public SuperAdminContentReportsController(ContentSafetyService safety) {
        this.safety = safety;
    }

    @GetMapping
    public List<ContentSafetyStore.ContentReport> list(@RequestParam(required = false) String status) {
        return safety.adminReports(status);
    }

    public record ResolveBody(String status, String note) {
    }

    @PostMapping("/{id}/resolve")
    public Map<String, Boolean> resolve(@PathVariable UUID id, @RequestBody ResolveBody body) {
        safety.resolveReport(id, body.status(), body.note());
        return Map.of("ok", true);
    }
}