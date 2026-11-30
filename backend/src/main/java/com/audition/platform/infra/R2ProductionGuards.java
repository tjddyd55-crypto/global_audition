package com.audition.platform.infra;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 운영에서는 계약·개인 문서 전용 R2 버킷이 공개 이미지 버킷과 분리되어 있어야 한다.
 */
@Component
@Order(51)
public class R2ProductionGuards implements ApplicationRunner {

    private final PaymentEnvironmentGuard paymentGuard;
    private final String publicBucket;
    private final String privateBucket;

    public R2ProductionGuards(
            PaymentEnvironmentGuard paymentGuard,
            @Value("${app.r2.bucket:}") String publicBucket,
            @Value("${app.r2.private-bucket:}") String privateBucket) {
        this.paymentGuard = paymentGuard;
        this.publicBucket = trim(publicBucket);
        this.privateBucket = trim(privateBucket);
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!paymentGuard.production()) {
            return;
        }
        if (!StringUtils.hasText(privateBucket)) {
            throw new IllegalStateException(
                    "[r2] R2_PRIVATE_BUCKET (app.r2.private-bucket) is required in production for contracts and private documents.");
        }
        if (privateBucket.equalsIgnoreCase(publicBucket)) {
            throw new IllegalStateException(
                    "[r2] R2_PRIVATE_BUCKET must differ from R2_BUCKET in production.");
        }
    }

    private static String trim(String raw) {
        return raw == null ? "" : raw.trim();
    }
}