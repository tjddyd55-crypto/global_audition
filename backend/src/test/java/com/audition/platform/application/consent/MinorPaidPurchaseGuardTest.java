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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MinorPaidPurchaseGuardTest {

    private static MinorPolicyService.Policy krPolicy() {
        return new MinorPolicyService.Policy(
                "KR", 19, 14, true, true, false, null, null);
    }

    @Test
    void blocksKnownMinorWhenFlagDisabled() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        user.setBirthDate(LocalDate.now().minusYears(16));
        user.setCountryCode("KR");
        UserRepository users = mock(UserRepository.class);
        when(users.findById(id)).thenReturn(Optional.of(user));
        MinorPolicyService policies = mock(MinorPolicyService.class);
        when(policies.status(user)).thenReturn(new MinorPolicyService.Status(
                16, true, true, false, false, krPolicy()));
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
        user.setCountryCode("KR");
        UserRepository users = mock(UserRepository.class);
        when(users.findById(id)).thenReturn(Optional.of(user));
        MinorPolicyService policies = mock(MinorPolicyService.class);
        when(policies.status(user)).thenReturn(new MinorPolicyService.Status(
                16, true, true, false, true, krPolicy()));
        PaymentGuardProperties props = new PaymentGuardProperties();
        props.setMinorPaidPurchaseAllowed(true);
        MinorPaymentGuard guard = new MinorPaymentGuard(users, policies, props);
        assertDoesNotThrow(() -> guard.require(id));
    }

    @Test
    void blocksWhenBirthDateUnknown() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        user.setCountryCode("KR");
        UserRepository users = mock(UserRepository.class);
        when(users.findById(id)).thenReturn(Optional.of(user));
        MinorPolicyService policies = mock(MinorPolicyService.class);
        when(policies.status(user)).thenReturn(new MinorPolicyService.Status(
                null, false, false, false, false, krPolicy()));
        MinorPaymentGuard guard = new MinorPaymentGuard(users, policies, new PaymentGuardProperties());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> guard.require(id));
        assertEquals(MinorPaymentGuard.PAID_PURCHASE_ADULT_VERIFICATION_REQUIRED, ex.getReason());
    }

    @Test
    void blocksWhenPolicyCountryMissing() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        user.setBirthDate(LocalDate.now().minusYears(25));
        UserRepository users = mock(UserRepository.class);
        when(users.findById(id)).thenReturn(Optional.of(user));
        MinorPolicyService policies = mock(MinorPolicyService.class);
        when(policies.status(user)).thenReturn(new MinorPolicyService.Status(
                25, true, false, false, false, MinorPolicyService.resolvePolicy(java.util.Map.of(), null)));
        MinorPaymentGuard guard = new MinorPaymentGuard(users, policies, new PaymentGuardProperties());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> guard.require(id));
        assertEquals(MinorPaymentGuard.PAID_PURCHASE_ADULT_VERIFICATION_REQUIRED, ex.getReason());
    }

    @Test
    void allowsAdultKr() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        user.setCountryCode("KR");
        user.setBirthDate(LocalDate.now().minusYears(25));
        UserRepository users = mock(UserRepository.class);
        when(users.findById(id)).thenReturn(Optional.of(user));
        MinorPolicyService policies = mock(MinorPolicyService.class);
        MinorPolicyService.Status adult = MinorPolicyService.evaluate(user.getBirthDate(), krPolicy(), false);
        when(policies.status(user)).thenReturn(adult);
        MinorPaymentGuard guard = new MinorPaymentGuard(users, policies, new PaymentGuardProperties());
        assertDoesNotThrow(() -> guard.require(id));
    }

    @Test
    void krMajorityBoundaryMinorDayBefore() {
        LocalDate birth = LocalDate.now().minusYears(19).plusDays(1);
        MinorPolicyService.Status s = MinorPolicyService.evaluate(birth, krPolicy(), true);
        assertTrue(s.ageKnown());
        assertTrue(s.minor(), "만 19세(KR) 생일 전날은 미성년");
    }

    @Test
    void krMajorityBoundaryAdultOnBirthday() {
        LocalDate birth = LocalDate.now().minusYears(19);
        MinorPolicyService.Status s = MinorPolicyService.evaluate(birth, krPolicy(), true);
        assertTrue(s.ageKnown());
        assertTrue(!s.minor(), "만 19세(KR) 생일 당일부터 성인");
    }
}