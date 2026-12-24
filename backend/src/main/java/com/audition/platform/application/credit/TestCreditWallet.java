package com.audition.platform.application.credit;

import com.audition.platform.domain.credit.UserCredit;

/**
 * 지갑의 총잔액과 테스트 잔액을 같은 잠금 안에서 맞춘다.
 * 소비는 운영(LIVE·무료) 크레딧을 먼저 쓰고, 허용된 경우에만 TEST/MOCK 잔액을 쓴다.
 */
public final class TestCreditWallet {

    private TestCreditWallet() {
    }

    public static void grantPayment(UserCredit wallet, String environment, long amount) {
        if (amount <= 0 || !TestCreditEnvironment.restricted(environment)) {
            return;
        }
        wallet.setTestBalance(wallet.getTestBalance() + amount);
    }

    public static void refundPayment(UserCredit wallet, String environment, long credits) {
        if (credits <= 0 || !TestCreditEnvironment.restricted(environment)) {
            return;
        }
        long next = wallet.getTestBalance() - credits;
        wallet.setTestBalance(Math.max(0, next));
    }

    public static void restore(UserCredit wallet, long testCredits) {
        if (testCredits <= 0) {
            return;
        }
        wallet.setTestBalance(wallet.getTestBalance() + testCredits);
    }

    /**
     * @return 이번 차감에 포함된 테스트 크레딧 수량
     */
    public static long consume(UserCredit wallet, long cost, boolean testCreditsSpendable) {
        long balance = wallet.getBalance();
        long testBalance = Math.min(wallet.getTestBalance(), balance);
        long operational = Math.max(0, balance - testBalance);
        if (balance < cost) {
            throw new InsufficientCreditsException(cost, testCreditsSpendable ? balance : operational);
        }
        if (!testCreditsSpendable && operational < cost) {
            throw new TestCreditsNotSpendableException(cost, operational, testBalance);
        }
        long fromTest = Math.max(0, cost - operational);
        wallet.setBalance(balance - cost);
        wallet.setTestBalance(testBalance - fromTest);
        return fromTest;
    }

    public static long spendable(UserCredit wallet, boolean testCreditsSpendable) {
        if (wallet == null) {
            return 0;
        }
        if (testCreditsSpendable) {
            return wallet.getBalance();
        }
        return Math.max(0, wallet.getBalance() - wallet.getTestBalance());
    }
}
