package com.audition.platform.application.credit;

import com.audition.platform.application.iap.IapTestCreditSpendAllowlist;
import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductionCreditSpendPolicyTest {

    @Test
    void nonProductionAllowsTestCreditSpend() {
        PaymentEnvironmentGuard guard = new PaymentEnvironmentGuard(
                new MockEnvironment().withProperty("app.runtime-environment", "development"));
        ProductionCreditSpendPolicy policy =
                new ProductionCreditSpendPolicy(guard, new IapTestCreditSpendAllowlist(""));
        assertTrue(policy.testCreditsSpendable(UUID.randomUUID()));
    }

    @Test
    void productionBlocksUnlessAllowlisted() {
        UUID reviewer = UUID.randomUUID();
        PaymentEnvironmentGuard guard = new PaymentEnvironmentGuard(
                new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "production"));
        ProductionCreditSpendPolicy closed =
                new ProductionCreditSpendPolicy(guard, new IapTestCreditSpendAllowlist(""));
        ProductionCreditSpendPolicy open =
                new ProductionCreditSpendPolicy(guard, new IapTestCreditSpendAllowlist(reviewer.toString()));
        assertFalse(closed.testCreditsSpendable(UUID.randomUUID()));
        assertFalse(closed.testCreditsSpendable(reviewer));
        assertTrue(open.testCreditsSpendable(reviewer));
        assertFalse(open.testCreditsSpendable(UUID.randomUUID()));
    }
}
