package com.audition.platform.application.payment;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** MOCK 결제가 현재 실행 환경에서 허용되지 않을 때(운영 등) 모든 결제 경로가 같은 응답을 낸다. */
public class MockPaymentDisabledException extends ResponseStatusException {

    public static final String CODE = "MOCK_DISABLED";

    public MockPaymentDisabledException() {
        super(HttpStatus.FORBIDDEN, CODE);
    }
}
