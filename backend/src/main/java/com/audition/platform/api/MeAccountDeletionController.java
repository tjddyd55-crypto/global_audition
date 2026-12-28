package com.audition.platform.api;

import com.audition.platform.application.account.AccountDeletionService;
import com.audition.platform.application.account.AccountDeletionService.Eligibility;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/me/account-deletion")
public class MeAccountDeletionController {

    private final AccountDeletionService deletion;

    public MeAccountDeletionController(AccountDeletionService deletion) {
        this.deletion = deletion;
    }

    @GetMapping("/eligibility")
    public Eligibility eligibility() {
        return deletion.eligibility(requireUser());
    }

    public record DeleteBody(
            String currentPassword,
            boolean agreeCreditForfeit,
            String confirmPhrase,
            String socialProvider,
            String socialIdToken,
            String socialNonce) {
    }

    @PostMapping
    public Map<String, Boolean> delete(@RequestBody DeleteBody body) {
        deletion.deleteSelf(
                body.currentPassword(),
                body.agreeCreditForfeit(),
                body.confirmPhrase(),
                body.socialProvider(),
                body.socialIdToken(),
                body.socialNonce());
        return Map.of("ok", true);
    }

    private static UUID requireUser() {
        UUID id = SecurityUtils.getCurrentUserId();
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        return id;
    }
}