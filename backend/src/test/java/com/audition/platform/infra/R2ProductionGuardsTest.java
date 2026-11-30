package com.audition.platform.infra;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class R2ProductionGuardsTest {

    @Test
    void productionRequiresPrivateBucketAndCredentials() {
        PaymentEnvironmentGuard guard = mock(PaymentEnvironmentGuard.class);
        when(guard.production()).thenReturn(true);
        final R2ProductionGuards missingPrivateBucket =
                new R2ProductionGuards(guard, "pub", "", "", "");
        assertThrows(IllegalStateException.class, () -> missingPrivateBucket.run(null));
        final R2ProductionGuards missingPrivateKeys =
                new R2ProductionGuards(guard, "pub", "priv", "", "");
        assertThrows(IllegalStateException.class, () -> missingPrivateKeys.run(null));
        final R2ProductionGuards sameBucket =
                new R2ProductionGuards(guard, "pub", "pub", "a", "b");
        assertThrows(IllegalStateException.class, () -> sameBucket.run(null));
        final R2ProductionGuards ok = new R2ProductionGuards(guard, "pub", "priv", "a", "b");
        assertDoesNotThrow(() -> ok.run(null));
    }

    @Test
    void devSkipsGuards() {
        PaymentEnvironmentGuard guard = mock(PaymentEnvironmentGuard.class);
        when(guard.production()).thenReturn(false);
        final R2ProductionGuards g = new R2ProductionGuards(guard, "pub", "", "", "");
        assertDoesNotThrow(() -> g.run(null));
    }
}