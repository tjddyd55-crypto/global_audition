package com.audition.platform.application.credit;

import com.audition.platform.application.iap.IapTestCreditSpendAllowlist;
import com.audition.platform.application.payment.PaymentEnvironmentGuard;

import com.audition.platform.api.dto.CreditPolicyPublicDto;
import com.audition.platform.application.fee.GlobalApplicationFeeService;
import com.audition.platform.domain.credit.CreditTransaction;
import com.audition.platform.domain.credit.CreditPolicy;
import com.audition.platform.domain.credit.CreditPolicyRepository;
import com.audition.platform.domain.credit.CreditTransactionRepository;
import com.audition.platform.domain.credit.UserCredit;
import com.audition.platform.domain.credit.UserCreditRepository;
import com.audition.platform.domain.payment.PaymentOrder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CreditServiceTest {
    private static final PaymentEnvironmentGuard MOCK_ALLOWED_GUARD = new PaymentEnvironmentGuard(
            new org.springframework.mock.env.MockEnvironment()
                    .withProperty("app.runtime-environment", "test")
                    .withProperty("app.payment.mock.allowed", "true"));


    private CreditPolicyRepository policyRepository;
    private UserCreditRepository walletRepository;
    private CreditTransactionRepository txRepository;
    private CreditService creditService;
    private GlobalApplicationFeeService applicationFeeService;

    @BeforeEach
    void setUp() {
        policyRepository = mock(CreditPolicyRepository.class);
        walletRepository = mock(UserCreditRepository.class);
        txRepository = mock(CreditTransactionRepository.class);
        applicationFeeService = mock(GlobalApplicationFeeService.class);
        CreditPolicyPublicSnapshotCache cache = new CreditPolicyPublicSnapshotCache();
        creditService = new CreditService(
                policyRepository,
                walletRepository,
                txRepository,
                cache,
                applicationFeeService,
                MOCK_ALLOWED_GUARD,
                spendPolicy(MOCK_ALLOWED_GUARD));
    }

    @Test
    void zeroGlobalFeeSkipsDeductEvenIfLegacyPolicyHasCost() {
        UUID userId = UUID.randomUUID();
        when(policyRepository.findById(CreditPolicyKey.AUDITION_APPLY)).thenReturn(Optional.of(policy(true, 9)));
        when(applicationFeeService.currentAmountUsd()).thenReturn(0L);

        creditService.useCredits(userId, CreditPolicyKey.AUDITION_APPLY, "aud-1");

        verify(walletRepository, never()).findByUserIdForUpdate(any());
        verify(txRepository, never()).save(any());
    }

    @Test
    void applyDebitsGlobalFeeNotLegacyPolicyCost() {
        UUID userId = UUID.randomUUID();
        when(policyRepository.findById(CreditPolicyKey.AUDITION_APPLY)).thenReturn(Optional.of(policy(false, 9)));
        when(applicationFeeService.currentAmountUsd()).thenReturn(3L);
        UserCredit wallet = wallet(userId, 10);
        when(walletRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(wallet));

        creditService.useCredits(userId, CreditPolicyKey.AUDITION_APPLY, "aud-1");

        assertEquals(7, wallet.getBalance());
        CreditTransaction tx = savedTransaction();
        assertEquals(-3, tx.getAmount());
        assertEquals(3L, tx.getAppliedFeeUsd());
        assertEquals(3L, tx.getAppliedCreditQuantity());
        verify(txRepository, times(1)).save(any());
    }

    @Test
    void oneTwoAndThreeUsdDeductTheSameCreditQuantity() {
        UUID userId = UUID.randomUUID();
        for (long usd : new long[] {1L, 2L, 3L}) {
            when(applicationFeeService.currentAmountUsd()).thenReturn(usd);
            UserCredit wallet = wallet(userId, 10);
            when(walletRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(wallet));

            creditService.useCredits(userId, CreditPolicyKey.AUDITION_APPLY, "aud-" + usd);

            assertEquals(10 - usd, wallet.getBalance());
        }
        ArgumentCaptor<CreditTransaction> captor = ArgumentCaptor.forClass(CreditTransaction.class);
        verify(txRepository, times(3)).save(captor.capture());
        assertEquals(1L, captor.getAllValues().get(0).getAppliedFeeUsd());
        assertEquals(1L, captor.getAllValues().get(0).getAppliedCreditQuantity());
        assertEquals(2L, captor.getAllValues().get(1).getAppliedFeeUsd());
        assertEquals(3L, captor.getAllValues().get(2).getAppliedCreditQuantity());
    }

    @Test
    void insufficientCreditsExposesStructuredShortfall() {
        UUID userId = UUID.randomUUID();
        when(applicationFeeService.currentAmountUsd()).thenReturn(5L);
        when(walletRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(wallet(userId, 2)));

        InsufficientCreditsException ex = assertThrows(
                InsufficientCreditsException.class,
                () -> creditService.useCredits(userId, CreditPolicyKey.AUDITION_APPLY, "aud-1"));
        assertEquals(5, ex.getRequiredCredits());
        assertEquals(2, ex.getCurrentCredits());
        assertEquals(3, ex.getShortfallCredits());
        assertEquals("INSUFFICIENT_CREDITS", InsufficientCreditsException.CODE);
        verify(txRepository, never()).save(any());
    }

    @Test
    void signupRewardIsIdempotent() {
        UUID userId = UUID.randomUUID();
        when(policyRepository.findById(CreditPolicyKey.SIGNUP_CREDIT)).thenReturn(Optional.of(policy(true, 10)));
        when(txRepository.existsByUserIdAndTypeAndReason(userId, CreditTransactionType.GRANT, CreditService.REASON_SIGNUP_REWARD))
                .thenReturn(true);
        when(walletRepository.findById(userId)).thenReturn(Optional.of(wallet(userId, 10)));

        long balance = creditService.grantSignupRewardIfEnabled(userId);
        assertEquals(10, balance);
        verify(txRepository, never()).save(any());
    }

    @Test
    void signupRewardDisabledDoesNotGrant() {
        UUID userId = UUID.randomUUID();
        when(policyRepository.findById(CreditPolicyKey.SIGNUP_CREDIT)).thenReturn(Optional.of(policy(false, 10)));
        when(walletRepository.findById(userId)).thenReturn(Optional.of(wallet(userId, 0)));

        assertEquals(0, creditService.grantSignupRewardIfEnabled(userId));
        verify(txRepository, never()).save(any());
    }

    @Test
    void publicSnapshotUsesGlobalFee() {
        when(policyRepository.findById(CreditPolicyKey.AUDITION_APPLY)).thenReturn(Optional.of(policy(false, 9)));
        when(applicationFeeService.currentAmountUsd()).thenReturn(0L);
        CreditPolicyPublicDto free = creditService.getPolicyPublicSnapshot(CreditPolicyKey.AUDITION_APPLY);
        assertEquals("FREE", free.getApplicationPaymentMode());
        assertEquals(0, free.getApplicationFeeCredits());
        assertEquals(0, free.getApplicationFeeUsd());
        assertFalse(free.isActive());

        when(applicationFeeService.currentAmountUsd()).thenReturn(2L);
        creditService = new CreditService(
                policyRepository,
                walletRepository,
                txRepository,
                new CreditPolicyPublicSnapshotCache(),
                applicationFeeService,
                MOCK_ALLOWED_GUARD,
                spendPolicy(MOCK_ALLOWED_GUARD));
        CreditPolicyPublicDto paid = creditService.getPolicyPublicSnapshot(CreditPolicyKey.AUDITION_APPLY);
        assertEquals("CREDIT", paid.getApplicationPaymentMode());
        assertEquals(2, paid.getApplicationFeeUsd());
        assertEquals(UsdCreditParity.creditsForUsd(2), paid.getApplicationFeeCredits());
        assertTrue(paid.isActive());
    }

    @Test
    void packageRefundDoesNotRewriteApplyFeeSnapshot() {
        UUID userId = UUID.randomUUID();
        PaymentOrder order = mock(PaymentOrder.class);
        when(order.getUserId()).thenReturn(userId);
        when(order.getOrderNo()).thenReturn("order-7");
        when(order.getCredits()).thenReturn(5L);
        when(order.getBonusCredits()).thenReturn(0L);
        when(txRepository.existsByUserIdAndTypeAndReferenceId(userId, CreditTransactionType.REFUND, "order-7"))
                .thenReturn(false);
        when(walletRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(wallet(userId, 10)));

        creditService.refundChargeFromPaymentOrder(order, "keep");

        CreditTransaction tx = savedTransaction();
        assertEquals(-5, tx.getAmount());
        assertEquals(CreditTransactionType.REFUND, tx.getType());
        assertNull(tx.getAppliedFeeUsd());
        assertNull(tx.getAppliedCreditQuantity());
    }

    @Test
    void adminDeductRejectsOverBalance() {
        UUID userId = UUID.randomUUID();
        when(walletRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(wallet(userId, 2)));
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> creditService.applyAdminBalanceDelta(userId, -5, UUID.randomUUID(), "사유"));
        assertEquals(400, ex.getStatusCode().value());
    }

    @Test
    void applyPaymentModeCreditWhenActiveCostPositive() {
        assertEquals(CreditService.MODE_CREDIT, CreditService.applyPaymentMode(policy(true, 2)));
        assertEquals(CreditService.MODE_FREE, CreditService.applyPaymentMode(policy(true, 0)));
        assertTrue(CreditService.MODE_FREE.equals(CreditService.applyPaymentMode(policy(false, 9))));
    }

    private static ProductionCreditSpendPolicy spendPolicy(PaymentEnvironmentGuard guard) {
        return new ProductionCreditSpendPolicy(guard, new IapTestCreditSpendAllowlist(""));
    }

    private static CreditPolicy policy(boolean active, long cost) {
        CreditPolicy p = new CreditPolicy();
        p.setPolicyKey(CreditPolicyKey.AUDITION_APPLY);
        p.setActive(active);
        p.setCost(cost);
        return p;
    }

    private CreditTransaction savedTransaction() {
        ArgumentCaptor<CreditTransaction> captor = ArgumentCaptor.forClass(CreditTransaction.class);
        verify(txRepository).save(captor.capture());
        return captor.getValue();
    }

    private static UserCredit wallet(UUID userId, long balance) {
        UserCredit w = new UserCredit();
        w.setUserId(userId);
        w.setBalance(balance);
        return w;
    }
}
