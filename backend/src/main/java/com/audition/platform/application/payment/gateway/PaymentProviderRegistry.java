package com.audition.platform.application.payment.gateway;

import com.audition.platform.application.payment.MockPaymentDisabledException;
import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class PaymentProviderRegistry {

    private final Map<String, PaymentGateway> byCode;
    private final PaymentEnvironmentGuard guard;

    public PaymentProviderRegistry(List<PaymentGateway> gateways, PaymentEnvironmentGuard guard) {
        this.byCode = gateways.stream()
                .collect(Collectors.toMap(g -> g.adapterCode().toUpperCase(Locale.ROOT), Function.identity(), (a, b) -> a));
        this.guard = guard;
    }

    /**
     * 주문 생성·승인·웹훅·환불·관리자 테스트가 모두 이 관문을 지난다.
     * MOCK 어댑터는 허용된 개발·테스트 환경이 아니면 environment 설정과 무관하게 거부한다.
     */
    public PaymentGateway require(String adapterCode) {
        if (adapterCode == null) {
            throw new PaymentGatewayException("ADAPTER_MISSING");
        }
        String code = adapterCode.trim().toUpperCase(Locale.ROOT);
        if (MockPaymentAdapter.CODE.equals(code) && !guard.mockAllowed()) {
            throw new MockPaymentDisabledException();
        }
        PaymentGateway gateway = byCode.get(code);
        if (gateway == null || !gateway.implemented()) {
            throw new PaymentGatewayException("ADAPTER_NOT_IMPLEMENTED");
        }
        return gateway;
    }
}
