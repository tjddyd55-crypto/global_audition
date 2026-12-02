package com.audition.platform.application.payment;

import com.audition.platform.domain.payment.PlatformPaymentSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * MOCK 결제는 명시적으로 허용된 개발·테스트 환경에서만 동작한다(fail-closed).
 *
 * <p>허용 조건(모두 충족):
 * <ol>
 *   <li>{@code app.payment.mock.allowed} ({@code APP_PAYMENT_MOCK_ALLOWED}) 가 {@code true}</li>
 *   <li>실행 환경 이름이 {@code app.payment.mock.environments}
 *       ({@code APP_PAYMENT_MOCK_ENVIRONMENTS}, 기본 {@code development,test,local}) 에 포함</li>
 *   <li>어떤 신호로도 운영 환경이 아님</li>
 * </ol>
 * 실행 환경 이름은 {@code RAILWAY_ENVIRONMENT_NAME} → {@code RAILWAY_ENVIRONMENT} → {@code app.runtime-environment}
 * 순서로 정한다. 알 수 없으면 차단한다. LIVE 결제는 이 단계에서 실행하지 않는다.
 */
@Component
public class PaymentEnvironmentGuard {

    public static final String MOCK = "MOCK";
    public static final String PAYPAL = "PAYPAL";
    static final String DEFAULT_MOCK_ENVIRONMENTS = "development,test,local";
    private static final Set<String> PRODUCTION_NAMES = Set.of("production", "prod");
    private static final Logger log = LoggerFactory.getLogger(PaymentEnvironmentGuard.class);

    private final Environment environment;
    private final boolean tossLiveEnabled;
    private final boolean paypalLiveEnabled;
    private final PaymentSettingsService paymentSettingsService;
    private final PayPalApiProperties payPalApiProperties;
    private final AtomicBoolean misconfigurationLogged = new AtomicBoolean();

    public PaymentEnvironmentGuard(Environment environment) {
        this(environment, false, false, null, null);
    }

    @Autowired
    public PaymentEnvironmentGuard(
            Environment environment,
            @Value("${app.payment.toss.live.enabled:false}") boolean tossLiveEnabled,
            @Value("${app.payment.paypal.live.enabled:false}") boolean paypalLiveEnabled,
            @Autowired(required = false) PaymentSettingsService paymentSettingsService,
            @Autowired(required = false) PayPalApiProperties payPalApiProperties) {
        this.environment = environment;
        this.tossLiveEnabled = tossLiveEnabled;
        this.paypalLiveEnabled = paypalLiveEnabled;
        this.paymentSettingsService = paymentSettingsService;
        this.payPalApiProperties = payPalApiProperties;
    }

    public boolean mockAllowed() {
        if (production()) {
            if (flagEnabled() && misconfigurationLogged.compareAndSet(false, true)) {
                log.warn("[payment] APP_PAYMENT_MOCK_ALLOWED=true is ignored in production. MOCK payments stay disabled.");
            }
            return false;
        }
        if (!flagEnabled()) {
            return false;
        }
        String name = environmentName();
        return !name.isEmpty() && allowedEnvironments().contains(name);
    }

    /** True when the adapter or the configured environment refers to the MOCK provider. */
    public static boolean isMock(String adapterCode, String environmentCode) {
        return MOCK.equalsIgnoreCase(trim(adapterCode)) || MOCK.equalsIgnoreCase(trim(environmentCode));
    }

    /** MOCK 이 아니거나, MOCK 이면서 현재 환경에서 허용된 경우에만 true. */
    public boolean permits(String adapterCode, String environmentCode) {
        return !isMock(adapterCode, environmentCode) || mockAllowed();
    }

    /**
     * Toss (and IAP LIVE gate) LIVE execution. Default false.
     * Production additionally requires super-admin payment channel: enabled + LIVE + complete LIVE keys/MID.
     */
    public boolean liveExecutionAllowed() {
        if (!tossLiveEnabled) {
            return false;
        }
        if (production()) {
            return tossSuperAdminChannelLiveReady();
        }
        return true;
    }

    public boolean paypalLiveExecutionAllowed() {
        if (!paypalLiveEnabled) {
            return false;
        }
        if (production()) {
            return payPalApiProperties != null && !payPalApiProperties.configuredBaseUsesSandboxHost();
        }
        return true;
    }

    public boolean liveExecutionAllowedFor(String adapterCode) {
        if (PAYPAL.equalsIgnoreCase(trim(adapterCode))) {
            return paypalLiveExecutionAllowed();
        }
        return liveExecutionAllowed();
    }

    /** Direct PayPal checkout is deferred; never expose it as a user-facing method in production (fail-closed). */
    public boolean payPalUserFacingAllowed() {
        return !production();
    }

    /**
     * Production must not treat Toss TEST keys, MOCK, or any non-LIVE PG environment as real paid credit grants.
     * LIVE is still gated by {@link #liveExecutionAllowed()} at order execution time.
     */
    public boolean paidCreditGrantAllowed(String adapterCode, String environmentCode) {
        if (!permits(adapterCode, environmentCode)) {
            return false;
        }
        if (production() && !"LIVE".equalsIgnoreCase(trim(environmentCode))) {
            return false;
        }
        return true;
    }

    public boolean production() {
        for (String key : new String[]{"RAILWAY_ENVIRONMENT_NAME", "RAILWAY_ENVIRONMENT", "app.runtime-environment"}) {
            if (PRODUCTION_NAMES.contains(normalized(environment.getProperty(key)))) {
                return true;
            }
        }
        for (String profile : environment.getActiveProfiles()) {
            if (PRODUCTION_NAMES.contains(normalized(profile))) {
                return true;
            }
        }
        return false;
    }

    String environmentName() {
        for (String key : new String[]{"RAILWAY_ENVIRONMENT_NAME", "RAILWAY_ENVIRONMENT", "app.runtime-environment"}) {
            String value = normalized(environment.getProperty(key));
            if (!value.isEmpty()) {
                return value;
            }
        }
        return "";
    }

    private boolean flagEnabled() {
        return "true".equals(normalized(environment.getProperty("app.payment.mock.allowed")));
    }

    private Set<String> allowedEnvironments() {
        String raw = environment.getProperty("app.payment.mock.environments", DEFAULT_MOCK_ENVIRONMENTS);
        return Arrays.stream(raw.split(","))
                .map(PaymentEnvironmentGuard::normalized)
                .filter(v -> !v.isEmpty() && !PRODUCTION_NAMES.contains(v))
                .collect(Collectors.toUnmodifiableSet());
    }

    private static String normalized(String value) {
        return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
    }

    private static String trim(String value) {
        return value == null ? "" : value.strip();
    }

    private boolean tossSuperAdminChannelLiveReady() {
        if (paymentSettingsService == null) {
            return false;
        }
        try {
            PlatformPaymentSettings row = paymentSettingsService.current();
            if (!row.isEnabled()) {
                return false;
            }
            if (!PaymentSettingsService.ENV_LIVE.equals(row.getEnvironment())) {
                return false;
            }
            return paymentSettingsService.isActivationComplete(row);
        } catch (RuntimeException ex) {
            return false;
        }
    }
}
