package com.audition.platform.application.iap;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IapGoogleTestCheckoutAllowlistTest {

    @Test
    void parsesCommaSeparatedUserIds() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        IapGoogleTestCheckoutAllowlist allowlist =
                new IapGoogleTestCheckoutAllowlist(first + ", " + second);
        assertTrue(allowlist.allows(first));
        assertTrue(allowlist.allows(second));
        assertFalse(allowlist.allows(UUID.randomUUID()));
    }

    @Test
    void blankListAllowsNobody() {
        IapGoogleTestCheckoutAllowlist allowlist = new IapGoogleTestCheckoutAllowlist("  ");
        assertFalse(allowlist.allows(UUID.randomUUID()));
    }

    @Test
    void invalidUserIdFailsClosedAtStartup() {
        assertThrows(IllegalArgumentException.class, () -> new IapGoogleTestCheckoutAllowlist("not-a-uuid"));
    }
}
