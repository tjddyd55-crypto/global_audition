package com.audition.platform.application.social;

import com.audition.platform.api.dto.AuthResponse;
import com.audition.platform.api.dto.SocialLoginRequest;
import com.audition.platform.api.dto.SocialLoginResponse;
import com.audition.platform.application.AuthService;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SocialAuthServiceFacebookTest {

    private SocialIdentityVerifier verifier;
    private SocialAccountStore store;
    private SocialSignupTickets tickets;
    private UserRepository users;
    private AuthService authService;
    private SocialAuthService service;

    @BeforeEach
    void setUp() {
        verifier = mock(SocialIdentityVerifier.class);
        store = mock(SocialAccountStore.class);
        tickets = mock(SocialSignupTickets.class);
        users = mock(UserRepository.class);
        authService = mock(AuthService.class);
        service = new SocialAuthService(verifier, store, tickets, users, authService);
    }

    @Test
    void linksExistingVerifiedEmailAccount() {
        UUID userId = UUID.randomUUID();
        User existing = activeUser(userId, "pat@example.com");
        AuthResponse session = new AuthResponse();
        session.setToken("session-token");
        when(verifier.verify(eq(SocialProvider.FACEBOOK), eq("EAA"), eq(null), eq(null)))
                .thenReturn(facebookIdentity("fb-1", "pat@example.com", true));
        when(store.findUserId(SocialProvider.FACEBOOK, "fb-1")).thenReturn(Optional.empty());
        when(users.findByEmail("pat@example.com")).thenReturn(Optional.of(existing));
        when(authService.issueSession(existing)).thenReturn(session);

        SocialLoginResponse response = service.login(loginRequest("EAA"));
        assertEquals("AUTHENTICATED", response.getStatus());
        verify(store).link(eq(userId), any(VerifiedSocialIdentity.class));
    }

    @Test
    void missingFacebookEmailRequiresEmailLikeOtherProviders() {
        when(verifier.verify(eq(SocialProvider.FACEBOOK), eq("EAA"), eq(null), eq(null)))
                .thenReturn(facebookIdentity("fb-2", null, false));
        when(store.findUserId(SocialProvider.FACEBOOK, "fb-2")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.login(loginRequest("EAA")));
        assertEquals(422, ex.getStatusCode().value());
        assertEquals("SOCIAL_EMAIL_REQUIRED", ex.getReason());
        verify(store, never()).link(any(), any());
    }

    @Test
    void deletionReauthRequiresLinkedFacebookIdentity() {
        UUID userId = UUID.randomUUID();
        when(verifier.verify(eq(SocialProvider.FACEBOOK), eq("EAA"), eq(null), eq(null)))
                .thenReturn(facebookIdentity("fb-3", "pat@example.com", true));
        when(store.linked(userId, SocialProvider.FACEBOOK, "fb-3")).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.requireLinkedIdentity(userId, loginRequest("EAA")));
        assertEquals(422, ex.getStatusCode().value());
        assertEquals("SOCIAL_REAUTH_MISMATCH", ex.getReason());
    }

    @Test
    void deletionReauthAcceptsLinkedFacebookIdentity() {
        UUID userId = UUID.randomUUID();
        when(verifier.verify(eq(SocialProvider.FACEBOOK), eq("EAA"), eq(null), eq(null)))
                .thenReturn(facebookIdentity("fb-3", "pat@example.com", true));
        when(store.linked(userId, SocialProvider.FACEBOOK, "fb-3")).thenReturn(true);
        service.requireLinkedIdentity(userId, loginRequest("EAA"));
        verify(store).linked(userId, SocialProvider.FACEBOOK, "fb-3");
    }

    private static SocialLoginRequest loginRequest(String token) {
        SocialLoginRequest request = new SocialLoginRequest();
        request.setProvider("FACEBOOK");
        request.setIdToken(token);
        return request;
    }

    private static VerifiedSocialIdentity facebookIdentity(String subject, String email, boolean verified) {
        return new VerifiedSocialIdentity(SocialProvider.FACEBOOK, subject, email, verified, false, "Pat");
    }

    private static User activeUser(UUID id, String email) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setAccountStatus("ACTIVE");
        return user;
    }
}
