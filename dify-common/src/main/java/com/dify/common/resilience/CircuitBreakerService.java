package com.dify.common.resilience;

import com.dify.common.http.LlmApiException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class CircuitBreakerService {

    private final CircuitBreakerRegistry registry;
    private final Map<String, CircuitBreaker> breakers = new ConcurrentHashMap<>();

    private CircuitBreaker getBreaker(String providerName) {
        return breakers.computeIfAbsent(providerName, name -> {
            log.info("[CB] creating circuit breaker for provider '{}'", name);
            return registry.circuitBreaker(name);
        });
    }

    @SuppressWarnings("unchecked")
    public <T> T call(String providerName, Supplier<T> fn) {
        CircuitBreaker cb = getBreaker(providerName);
        log.debug("[CB] {} state={}", providerName, cb.getState());

        Supplier<T> decorated = CircuitBreaker.decorateSupplier(cb, () ->
                callWithTypeRetry(providerName, fn));
        try {
            return decorated.get();
        } catch (CallNotPermittedException e) {
            log.warn("[CB] {} circuit breaker open, fast fail", providerName);
            throw new LlmApiException(LlmApiException.Type.UNKNOWN,
                    "Provider '" + providerName + "' 熔断中，暂不可用");
        }
    }

    public void callStream(String providerName, Runnable fn) {
        CircuitBreaker cb = getBreaker(providerName);
        Runnable decorated = CircuitBreaker.decorateRunnable(cb, () ->
                runWithTypeRetry(providerName, fn));

        try {
            decorated.run();
        } catch (CallNotPermittedException e) {
            log.warn("[CB] {} circuit breaker open, fast fail", providerName);
            throw new LlmApiException(LlmApiException.Type.UNKNOWN,
                    "Provider '" + providerName + "' 熔断中，暂不可用");
        }
    }

    private <T> T callWithTypeRetry(String providerName, Supplier<T> fn) {
        int timeoutRetries = 0;
        int rateLimitRetries = 0;
        final int MAX_TIMEOUT_RETRIES = 2;
        final int MAX_RATE_LIMIT_RETRIES = 2;

        while (true) {
            try {
                return fn.get();
            } catch (LlmApiException e) {
                switch (e.getType()) {
                    case TIMEOUT -> {
                        if (++timeoutRetries > MAX_TIMEOUT_RETRIES) {
                            log.warn("[Retry] {} 超时重试耗尽 ({}次)", providerName, MAX_TIMEOUT_RETRIES);
                            throw e;
                        }
                        log.warn("[Retry] {} 超时，第{}次重试 (1s后)", providerName, timeoutRetries);
                        sleep(1000);
                    }
                    case RATE_LIMITED -> {
                        if (++rateLimitRetries > MAX_RATE_LIMIT_RETRIES) {
                            log.warn("[Retry] {} 限流重试耗尽 ({}次)", providerName, MAX_RATE_LIMIT_RETRIES);
                            throw e;
                        }
                        long delay = 2000L * rateLimitRetries; // 2s, 4s
                        log.warn("[Retry] {} 限流，第{}次退避重试 ({}ms后)", providerName, rateLimitRetries, delay);
                        sleep(delay);
                    }
                    default -> throw e;
                }
            }
        }
    }

    private void runWithTypeRetry(String providerName, Runnable fn) {
        int timeoutRetries = 0;
        int rateLimitRetries = 0;

        while (true) {
            try {
                fn.run();
                return;
            } catch (LlmApiException e) {
                switch (e.getType()) {
                    case TIMEOUT -> {
                        if (++timeoutRetries > 2) throw e;
                        log.warn("[Retry] {} 超时，第{}次重试 (1s后)", providerName, timeoutRetries);
                        sleep(1000);
                    }
                    case RATE_LIMITED -> {
                        if (++rateLimitRetries > 2) throw e;
                        long delay = 2000L * rateLimitRetries;
                        log.warn("[Retry] {} 限流，第{}次退避重试 ({}ms后)", providerName, rateLimitRetries, delay);
                        sleep(delay);
                    }
                    default -> throw e;
                }
            }
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmApiException(LlmApiException.Type.UNKNOWN, "重试被中断");
        }
    }
}
