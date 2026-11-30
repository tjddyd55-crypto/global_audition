package com.audition.platform.infra;

import com.audition.platform.application.i18n.content.TranslationQueueProperties;
import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 운영 환경에서 전역 번역 문자 상한이 0(무제한)이면 기동을 막는다.
 */
@Component
@Order(50)
public class TranslationProductionGuards implements ApplicationRunner {

    private final PaymentEnvironmentGuard paymentGuard;
    private final TranslationQueueProperties properties;

    public TranslationProductionGuards(PaymentEnvironmentGuard paymentGuard, TranslationQueueProperties properties) {
        this.paymentGuard = paymentGuard;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!paymentGuard.production()) {
            return;
        }
        List<String> errors = new ArrayList<>();
        if (properties.getGlobalMonthlyBilledCharacters() <= 0) {
            errors.add("app.translation.queue.global-monthly-billed-characters must be > 0 in production "
                    + "(env APP_TRANSLATION_QUEUE_GLOBALMONTHLYBILLEDCHARACTERS)");
        }
        if (properties.getGlobalDailyBilledCharacters() <= 0) {
            errors.add("app.translation.queue.global-daily-billed-characters must be > 0 in production "
                    + "(env APP_TRANSLATION_QUEUE_GLOBAL_DAILY_BILLED_CHARACTERS)");
        }
        if (!errors.isEmpty()) {
            throw new IllegalStateException("[translation] Production quota misconfiguration: " + String.join("; ", errors));
        }
    }
}