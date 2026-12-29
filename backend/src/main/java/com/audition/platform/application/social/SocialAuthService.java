package com.audition.platform.application.social;

import com.audition.platform.api.dto.AuthResponse;
import com.audition.platform.api.dto.SignupRequest;
import com.audition.platform.api.dto.SocialLoginRequest;
import com.audition.platform.api.dto.SocialLoginResponse;
import com.audition.platform.api.dto.SocialSignupRequest;
import com.audition.platform.application.AuthService;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.UUID;

@Service
public class SocialAuthService {
    private final SocialIdentityVerifier verifier;
    private final SocialAccountStore store;
    private final SocialSignupTickets tickets;
    private final UserRepository users;
    private final AuthService authService;

    public SocialAuthService(
            SocialIdentityVerifier verifier,
            SocialAccountStore store,
            SocialSignupTickets tickets,
            UserRepository users,
            AuthService authService) {
        this.verifier = verifier;
        this.store = store;
        this.tickets = tickets;
        this.users = users;
        this.authService = authService;
    }

    @Transactional
    public SocialLoginResponse login(SocialLoginRequest request) {
        SocialProvider provider = requireProvider(request.getProvider());
        VerifiedSocialIdentity identity = verifier.verify(
                provider, request.getIdToken(), request.getNonce(), request.getFullName());
        return store.findUserId(provider, identity.subject())
                .map(this::sessionFor)
                .orElseGet(() -> linkOrRequireSignup(identity));
    }

    @Transactional
    public AuthResponse completeSignup(SocialSignupRequest request) {
        VerifiedSocialIdentity identity = tickets.parse(request.getSignupTicket());
        SignupRequest profile = request.getProfile();
        if (profile == null || profile.getRole() == null || profile.getRole().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "SOCIAL_SIGNUP_PROFILE_REQUIRED");
        }
        String email = requireSignupEmail(identity, profile.getEmail());
        profile.setEmail(email);
        profile.setPassword(UUID.randomUUID().toString());
        if ((profile.getName() == null || profile.getName().isBlank()) && identity.fullName() != null) {
            profile.setName(identity.fullName());
        }
        if (store.findUserId(identity.provider(), identity.subject()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "SOCIAL_ACCOUNT_IN_USE");
        }
        AuthResponse created = authService.signupSocial(profile, UUID.randomUUID() + UUID.randomUUID().toString());
        store.link(UUID.fromString(created.getUserId()), identity);
        return created;
    }

    public void requireLinkedIdentity(UUID userId, SocialLoginRequest request) {
        SocialProvider provider = requireProvider(request.getProvider());
        VerifiedSocialIdentity identity = verifier.verify(
                provider, request.getIdToken(), request.getNonce(), request.getFullName());
        if (!store.linked(userId, provider, identity.subject())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "SOCIAL_REAUTH_MISMATCH");
        }
    }

    private SocialLoginResponse sessionFor(UUID userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "SOCIAL_TOKEN_INVALID"));
        return SocialLoginResponse.authenticated(authService.issueSession(user));
    }

    private SocialLoginResponse linkOrRequireSignup(VerifiedSocialIdentity identity) {
        if (identity.email() != null && identity.emailVerified()) {
            return users.findByEmail(identity.email())
                    .map(existing -> linkExisting(existing, identity))
                    .orElseGet(() -> signupTicket(identity));
        }
        if (identity.email() == null || identity.email().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "SOCIAL_EMAIL_REQUIRED");
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "SOCIAL_EMAIL_UNVERIFIED");
    }

    private SocialLoginResponse linkExisting(User existing, VerifiedSocialIdentity identity) {
        if (!"ACTIVE".equals(existing.getAccountStatus())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "계정이 활성 상태가 아닙니다.");
        }
        store.link(existing.getId(), identity);
        return SocialLoginResponse.authenticated(authService.issueSession(existing));
    }

    private SocialLoginResponse signupTicket(VerifiedSocialIdentity identity) {
        return SocialLoginResponse.signupRequired(
                tickets.issue(identity),
                identity.email(),
                identity.fullName(),
                identity.privateRelay(),
                identity.provider().name());
    }

    private static String requireSignupEmail(VerifiedSocialIdentity identity, String requested) {
        if (identity.email() == null || identity.email().isBlank() || !identity.emailVerified()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "SOCIAL_EMAIL_REQUIRED");
        }
        if (requested != null && !requested.isBlank()
                && !identity.email().equals(requested.trim().toLowerCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "SOCIAL_EMAIL_MISMATCH");
        }
        return identity.email();
    }

    private static SocialProvider requireProvider(String raw) {
        SocialProvider provider = SocialLoginProperties.parseProvider(raw);
        if (provider == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "SOCIAL_PROVIDER_INVALID");
        }
        return provider;
    }
}
