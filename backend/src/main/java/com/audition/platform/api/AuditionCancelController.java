package com.audition.platform.api;

import com.audition.platform.api.dto.AuditionCancelExecuteRequest;
import com.audition.platform.application.audition.cancel.AuditionCancelService;
import com.audition.platform.application.audition.cancel.AuditionCancelService.AuditionCancelPreview;
import com.audition.platform.application.audition.cancel.AuditionCancelService.AuditionCancelResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/auditions/{id}/cancel")
public class AuditionCancelController {

    private final AuditionCancelService cancelService;

    public AuditionCancelController(AuditionCancelService cancelService) {
        this.cancelService = cancelService;
    }

    @GetMapping("/preview")
    public AuditionCancelPreview preview(@PathVariable("id") UUID auditionId) {
        return cancelService.preview(auditionId);
    }

    @PostMapping
    public AuditionCancelResult cancel(
            @PathVariable("id") UUID auditionId, @Valid @RequestBody AuditionCancelExecuteRequest body) {
        return cancelService.cancel(auditionId, body.getReason());
    }
}