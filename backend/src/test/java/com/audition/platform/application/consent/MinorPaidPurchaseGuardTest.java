package com.audition.platform.application.consent;

import com.audition.platform.application.payment.PaymentGuardProperties;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MinorPaidPurchaseGuardTest {

    @Test
    void blocksKnownMinorWhenFlagDisabled() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        user.setBirthDate(LocalDate.now().minusYears(16));
        UserRepository users = mock(UserRepository.class);
        when(users.findById(id)).thenReturn(Optional.of(user));
        MinorPolicyService policies = mock(MinorPolicyService.class);
        when(policies.status(user)).thenReturn(new MinorPolicyService.Status(
                16, true, true, false, false, mock(MinorPolicyService.Policy.class)));
        PaymentGuardProperties props = new PaymentGuardProperties();
        MinorPaymentGuard guard = new MinorPaymentGuard(users, policies, props);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> guard.require(id));
        assertEquals(MinorPaymentGuard.MINOR_PAID_PURCHASE_BLOCKED, ex.getReason());
    }

    @Test
    void allowsMinorWhenFlagEnabled() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        user.setBirthDate(LocalDate.now().minusYears(16));
        UserRepository users = mock(UserRepository.class);
        when(users.findById(id)).thenReturn(Optional.of(user));
        MinorPolicyService policies = mock(MinorPolicyService.class);
        when(policies.status(user)).thenReturn(new MinorPolicyService.Status(
                16, true, true, false, true, mock(MinorPolicyService.Policy.class)));
        PaymentGuardProperties props = new PaymentGuardProperties();
        props.setMinorPaidPurchaseAllowed(true);
        MinorPaymentGuard guard = new MinorPaymentGuard(users, policies, props);
        assertDoesNotThrow(() -> guard.require(id));
    }
}