package com.audition.platform.api;

import com.audition.platform.api.dto.VideoLinkValidateRequest;
import com.audition.platform.api.dto.VideoLinkValidateResponse;
import com.audition.platform.application.media.VideoLinkValidation;
import com.audition.platform.application.media.VideoMetadataService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/me/video-links")
public class VideoLinkController {

    private final VideoLinkValidation videoLinks;
    private final VideoMetadataService metadata;

    public VideoLinkController(VideoLinkValidation videoLinks, VideoMetadataService metadata) {
        this.videoLinks = videoLinks;
        this.metadata = metadata;
    }

    public record ResolveRequest(@NotBlank @Size(max = 2048) String url) {}

    @PostMapping("/resolve")
    public Map<String, String> resolve(@Valid @RequestBody ResolveRequest request) {
        return Map.of("url", videoLinks.resolveBilibili(request.url()));
    }

    @PostMapping("/validate")
    public VideoLinkValidateResponse validate(@Valid @RequestBody VideoLinkValidateRequest request) {
        String purpose = request.purpose() == null ? "AUDITION" : request.purpose().trim().toUpperCase();
        String canonical = "CHANNEL".equals(purpose)
                ? videoLinks.embeddable(request.url())
                : videoLinks.audition(request.url());
        return VideoLinkValidateResponse.from(metadata.validate(canonical));
    }
}
