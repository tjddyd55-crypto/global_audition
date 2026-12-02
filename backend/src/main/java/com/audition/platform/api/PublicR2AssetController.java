package com.audition.platform.api;

import com.audition.platform.application.storage.PublicR2AssetService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * R2 공개 버킷(이미지)만 백엔드 프록시로 제공합니다. {@code R2_PUBLIC_URL} 미설정 시 업로드 URL 생성에도 사용됩니다.
 */
@RestController
@RequestMapping("/api/public/r2")
public class PublicR2AssetController {

    private final PublicR2AssetService assetService;

    public PublicR2AssetController(PublicR2AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping("/**")
    public ResponseEntity<byte[]> getAsset(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String prefix = PublicR2AssetService.PROXY_PATH_PREFIX;
        if (!uri.startsWith(prefix)) {
            return ResponseEntity.notFound().build();
        }
        String remainder = uri.substring(prefix.length());
        PublicR2AssetService.PublicR2AssetPayload payload = assetService.fetch(remainder);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(payload.contentType()));
        headers.set(HttpHeaders.CACHE_CONTROL, payload.cacheControl());
        if (payload.etag() != null && !payload.etag().isBlank()) {
            headers.setETag(payload.etag());
        }
        headers.add("X-Content-Type-Options", "nosniff");

        return ResponseEntity.ok()
                .headers(headers)
                .body(payload.body());
    }
}