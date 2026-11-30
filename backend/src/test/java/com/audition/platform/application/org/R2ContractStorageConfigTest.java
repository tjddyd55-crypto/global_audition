package com.audition.platform.application.org;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class R2ContractStorageConfigTest {

    @Test
    void productionNotReadyWithoutPrivateCredentials() {
        PaymentEnvironmentGuard env = mock(PaymentEnvironmentGuard.class);
        when(env.production()).thenReturn(true);
        R2ContractStorage storage = new R2ContractStorage(
                env,
                "https://example.r2.cloudflarestorage.com",
                "",
                "public-bucket",
                "private-bucket",
                "pub-ak",
                "pub-sk",
                "",
                "",
                "auto");
        assertFalse(storage.ready());
    }

    @Test
    void devFallsBackToPublicBucketAndKeys() {
        PaymentEnvironmentGuard env = mock(PaymentEnvironmentGuard.class);
        when(env.production()).thenReturn(false);
        R2ContractStorage storage = new R2ContractStorage(
                env,
                "https://example.r2.cloudflarestorage.com",
                "",
                "only-bucket",
                "",
                "ak",
                "sk",
                "",
                "",
                "auto");
        assertTrue(storage.ready());
    }
}