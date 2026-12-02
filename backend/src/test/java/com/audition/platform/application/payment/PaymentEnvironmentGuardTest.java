package com.audition.platform.application.payment;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentEnvironmentGuardTest {

    private static PaymentEnvironmentGuard guard(MockEnvironment env) {
        boolean tossLive = "true".equalsIgnoreCase(env.getProperty("app.payment.toss.live.enabled"));
        boolean paypalLive = "true".equalsIgnoreCase(env.getProperty("app.payment.paypal.live.enabled"));
        return new PaymentEnvironmentGuard(env, tossLive, paypalLive, null, null);
    }

    @Test
    void developmentWithExplicitFlagAllowsMock() {
        var env = new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT_NAME", "development")
                .withProperty("app.payment.mock.allowed", "true");
        assertTrue(guard(env).mockAllowed());
        assertTrue(guard(env).permits("MOCK", "MOCK"));
        assertFalse(guard(env).liveExecutionAllowed());
    }

    @Test
    void tossLiveRequiresExplicitFlag() {
        var env = new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT_NAME", "development")
                .withProperty("app.payment.toss.live.enabled", "true");
        assertTrue(guard(env).liveExecutionAllowed());
        assertFalse(guard(new MockEnvironment()).liveExecutionAllowed());
    }

    @Test
    void productionTossLiveStaysBlockedWithoutChannel() {
        var prod = new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT_NAME", "production")
                .withProperty("app.payment.toss.live.enabled", "true");
        assertFalse(guard(prod).liveExecutionAllowed());
    }

    @Test
    void developmentWithoutFlagBlocksMock() {
        assertFalse(guard(new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "development")).mockAllowed());
    }

    /** 2.3-10: APP_PAYMENT_MOCK_ALLOWED=true 이어도 production 이면 차단. */
    @Test
    void productionBlocksMockEvenWhenFlagIsTrue() {
        var railway = new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT_NAME", "production")
                .withProperty("app.payment.mock.allowed", "true")
                .withProperty("app.payment.mock.environments", "development,production");
        assertFalse(guard(railway).mockAllowed());
        assertTrue(guard(railway).production());

        var legacyVariable = new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT", "production")
                .withProperty("app.runtime-environment", "test")
                .withProperty("app.payment.mock.allowed", "true");
        assertFalse(guard(legacyVariable).mockAllowed());

        var profile = new MockEnvironment()
                .withProperty("app.runtime-environment", "test")
                .withProperty("app.payment.mock.allowed", "true");
        profile.setActiveProfiles("prod");
        assertFalse(guard(profile).mockAllowed());
    }

    /** 2.3-9: 환경 이름이 없고 프로필도 없으면 차단(fail-closed). */
    @Test
    void unknownEnvironmentBlocksMock() {
        assertFalse(guard(new MockEnvironment()).mockAllowed());
        assertFalse(guard(new MockEnvironment().withProperty("app.payment.mock.allowed", "true")).mockAllowed());
        assertFalse(guard(new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT_NAME", "staging")
                .withProperty("app.payment.mock.allowed", "true")).mockAllowed());
    }

    @Test
    void mockIsRecognisedByAdapterCodeOrEnvironment() {
        var blocked = guard(new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "production"));
        assertFalse(blocked.permits("MOCK", "TEST"), "TEST environment must not bypass the MOCK adapter check");
        assertFalse(blocked.permits("TOSS", "MOCK"));
        assertTrue(blocked.permits("TOSS", "TEST"));
        assertTrue(blocked.permits("PAYPAL", "TEST"));
    }

    @Test
    void productionBlocksPayPalUserFacingAndTestCreditGrants() {
        var prod = guard(new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "production"));
        assertFalse(prod.payPalUserFacingAllowed());
        assertFalse(prod.paidCreditGrantAllowed("TOSS", "TEST"));
        assertTrue(prod.paidCreditGrantAllowed("TOSS", "LIVE"));
    }

    @Test
    void developmentAllowsTestCreditGrantPath() {
        var dev = guard(new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT_NAME", "development")
                .withProperty("app.payment.mock.allowed", "true"));
        assertTrue(dev.payPalUserFacingAllowed());
        assertTrue(dev.paidCreditGrantAllowed("TOSS", "TEST"));
    }
}
