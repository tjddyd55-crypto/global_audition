package com.audition.platform.api;

import com.audition.platform.application.social.FacebookDataDeletionService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Meta 앱 검수용 데이터 삭제 콜백. {@code /api/auth/**} 는 공개이며,
 * 서명 검증은 {@link FacebookDataDeletionService} 가 담당한다.
 */
@RestController
@RequestMapping("/api/auth/social/facebook/data-deletion")
public class FacebookDataDeletionController {
    private final FacebookDataDeletionService deletion;

    public FacebookDataDeletionController(FacebookDataDeletionService deletion) {
        this.deletion = deletion;
    }

    @PostMapping(consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public Map<String, String> accept(@RequestParam("signed_request") String signedRequest) {
        return deletion.accept(signedRequest);
    }

    @GetMapping("/{confirmationCode}")
    public Map<String, String> status(@PathVariable String confirmationCode) {
        return deletion.status(confirmationCode);
    }
}
