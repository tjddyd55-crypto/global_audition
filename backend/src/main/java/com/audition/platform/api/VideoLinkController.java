package com.audition.platform.api;

import com.audition.platform.application.media.VideoLinkValidation;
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

    public VideoLinkController(VideoLinkValidation videoLinks) {
        this.videoLinks = videoLinks;
    }

    public record ResolveRequest(@NotBlank @Size(max = 2048) String url) {}

    @PostMapping("/resolve")
    public Map<String, String> resolve(@Valid @RequestBody ResolveRequest request) {
        return Map.of("url", videoLinks.resolveBilibili(request.url()));
    }
}