package com.audition.platform.application.credit;

import com.audition.platform.domain.credit.UserCredit;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TestCreditWalletTest {

    @Test
    void productionSpendUsesOperationalCreditsFirst() {
        UserCredit wallet = wallet(8, 5);
        long fromTest = TestCreditWallet.consume(wallet, 3, false);
        assertEquals(0, fromTest);
        assertEquals(5, wallet.getBalance());
        assertEquals(5, wallet.getTestBalance());
    }

    @Test
    void productionBlocksWhenOnlyTestCreditsRemain() {
        UserCredit wallet = wallet(5, 5);
        TestCreditsNotSpendableException ex = assertThrows(
                TestCreditsNotSpendableException.class,
                () -> TestCreditWallet.consume(wallet, 1, false));
        assertEquals(TestCreditsNotSpendableException.CODE, "TEST_CREDITS_NOT_SPENDABLE");
        assertEquals(0, ex.getSpendableCredits());
        assertEquals(5, ex.getTestCredits());
        assertEquals(5, wallet.getBalance());
    }

    @Test
    void nonProductionMayConsumeTestCreditsAfterOperational() {
        UserCredit wallet = wallet(6, 4);
        long fromTest = TestCreditWallet.consume(wallet, 3, true);
        assertEquals(1, fromTest);
        assertEquals(3, wallet.getBalance());
        assertEquals(3, wallet.getTestBalance());
    }

    @Test
    void paymentGrantAndRefundKeepTestBalanceAligned() {
        UserCredit wallet = wallet(0, 0);
        wallet.setBalance(4);
        TestCreditWallet.grantPayment(wallet, "TEST", 4);
        assertEquals(4, wallet.getTestBalance());
        wallet.setBalance(1);
        TestCreditWallet.refundPayment(wallet, "TEST", 3);
        assertEquals(1, wallet.getTestBalance());
        TestCreditWallet.grantPayment(wallet, "LIVE", 10);
        assertEquals(1, wallet.getTestBalance());
    }

    private static UserCredit wallet(long balance, long testBalance) {
        UserCredit wallet = new UserCredit();
        wallet.setUserId(UUID.randomUUID());
        wallet.setBalance(balance);
        wallet.setTestBalance(testBalance);
        return wallet;
    }
}
