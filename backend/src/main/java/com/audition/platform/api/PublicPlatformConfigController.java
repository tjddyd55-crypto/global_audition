package com.audition.platform.api;

import com.audition.platform.application.media.VideoProviderPolicy;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicPlatformConfigController {

    private final VideoProviderPolicy videoProviderPolicy;

    public PublicPlatformConfigController(VideoProviderPolicy videoProviderPolicy) {
        this.videoProviderPolicy = videoProviderPolicy;
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        return Map.of("videoBilibiliEnabled", videoProviderPolicy.bilibiliEnabled());
    }
}