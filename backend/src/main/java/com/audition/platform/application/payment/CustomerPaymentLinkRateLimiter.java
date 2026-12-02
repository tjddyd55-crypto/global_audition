package com.audition.platform.application.payment;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class CustomerPaymentLinkRateLimiter {

    private static final int CONTEXT_PER_IP_15M = 120;
    private static final int PAYMENT_PER_USER_15M = 40;

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public void checkPublicContext(String clientKey) {
        check("ctx:" + clientKey, 15 * 60, CONTEXT_PER_IP_15M, "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
    }

    public void checkPaymentMutation(String userKey) {
        check("pay:" + userKey, 15 * 60, PAYMENT_PER_USER_15M, "결제 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
    }

    private void check(String key, int windowSeconds, int max, String message) {
        Window w = windows.computeIfAbsent(key, k -> new Window());
        synchronized (w) {
            long bucket = Instant.now().getEpochSecond() / windowSeconds;
            if (w.bucket != bucket) {
                w.bucket = bucket;
                w.count = 0;
            }
            if (w.count >= max) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, message);
            }
            w.count++;
        }
    }

    private static final class Window {
        private long bucket = -1;
        private int count;
    }
}