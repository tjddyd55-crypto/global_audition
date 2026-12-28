package com.audition.platform.application.social;

import com.audition.platform.infra.TestJwtSecrets;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocialSignupTicketsTest {

    @Test
    void roundTripPreservesRelayIdentity() {
        SocialSignupTickets tickets = new SocialSignupTickets(
                TestJwtSecrets.ACCEPTABLE, new SocialLoginProperties("g", "a", 900));
        VerifiedSocialIdentity identity = new VerifiedSocialIdentity(
                SocialProvider.APPLE, "apple-sub", "x@privaterelay.appleid.com", true, true, "Kim");
        VerifiedSocialIdentity parsed = tickets.parse(tickets.issue(identity));
        assertEquals(SocialProvider.APPLE, parsed.provider());
        assertEquals("apple-sub", parsed.subject());
        assertEquals("x@privaterelay.appleid.com", parsed.email());
        assertTrue(parsed.privateRelay());
        assertEquals("Kim", parsed.fullName());
    }

    @Test
    void rejectsTamperedTicket() {
        SocialSignupTickets tickets = new SocialSignupTickets(
                TestJwtSecrets.ACCEPTABLE, new SocialLoginProperties("g", "a", 900));
        assertThrows(ResponseStatusException.class, () -> tickets.parse("not-a-ticket"));
    }
}
