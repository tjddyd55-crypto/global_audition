package com.audition.platform.api;

import com.audition.platform.application.safety.ContentSafetyService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/me")
public class MeContentSafetyController {

    private final ContentSafetyService safety;

    public MeContentSafetyController(ContentSafetyService safety) {
        this.safety = safety;
    }

    public record ReportBody(String targetType, UUID targetId, String reason, String detail, Boolean blockUser) {
    }

    @PostMapping("/content-reports")
    public Map<String, Object> report(@RequestBody ReportBody body) {
        UUID id = safety.reportContent(
                body.targetType(),
                body.targetId(),
                body.reason(),
                body.detail(),
                Boolean.TRUE.equals(body.blockUser()));
        return Map.of("id", id.toString());
    }

    @PostMapping("/user-blocks/{blockedUserId}")
    public Map<String, Boolean> block(@PathVariable UUID blockedUserId) {
        safety.blockUser(blockedUserId);
        return Map.of("ok", true);
    }

    @DeleteMapping("/user-blocks/{blockedUserId}")
    public Map<String, Boolean> unblock(@PathVariable UUID blockedUserId) {
        safety.unblockUser(blockedUserId);
        return Map.of("ok", true);
    }

    @GetMapping("/user-blocks")
    public List<String> blocks() {
        return safety.myBlocks().stream().map(UUID::toString).toList();
    }
}