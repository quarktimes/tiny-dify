package com.dify.common.http;

import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.sse.EventSource;
import okhttp3.sse.EventSourceListener;
import okhttp3.sse.EventSources;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.ResponseErrorHandler;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class LlmHttpClient {

    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private final RestTemplate restTemplate;
    private final RestTemplate healthCheckRestTemplate;
    private final OkHttpClient okHttpClient;
    private final EventSource.Factory eventSourceFactory;

    public LlmHttpClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(60_000);
        this.restTemplate = new RestTemplate(factory);
        this.restTemplate.setErrorHandler(newErrorHandler());

        SimpleClientHttpRequestFactory healthFactory = new SimpleClientHttpRequestFactory();
        healthFactory.setConnectTimeout(5000);
        healthFactory.setReadTimeout(10_000);
        this.healthCheckRestTemplate = new RestTemplate(healthFactory);
        this.healthCheckRestTemplate.setErrorHandler(newErrorHandler());

        this.okHttpClient = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();

        this.eventSourceFactory = EventSources.createFactory(okHttpClient);
    }

    private static ResponseErrorHandler newErrorHandler() {
        return new ResponseErrorHandler() {
            @Override
            public boolean hasError(ClientHttpResponse response) {
                return false;
            }

            @Override
            public void handleError(ClientHttpResponse response) {
            }
        };
    }

    public String post(String url, Map<String, String> headers, String body) {
        long start = System.currentTimeMillis();
        try {
            HttpHeaders httpHeaders = new HttpHeaders();
            if (headers != null) {
                headers.forEach(httpHeaders::set);
            }
            httpHeaders.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);

            HttpEntity<String> entity = new HttpEntity<>(body, httpHeaders);
            ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.POST, entity, String.class);

            long elapsed = System.currentTimeMillis() - start;
            HttpStatusCode statusCode = response.getStatusCode();
            log.info("[LLM] POST {} | status={} | duration={}ms", url, statusCode.value(), elapsed);

            if (statusCode.is2xxSuccessful()) {
                return response.getBody();
            }

            throw toException(statusCode.value(), null, response.getBody());
        } catch (ResourceAccessException e) {
            long elapsed = System.currentTimeMillis() - start;
            log.warn("[LLM] POST {} | timeout | duration={}ms", url, elapsed);
            throw new LlmApiException(LlmApiException.Type.TIMEOUT, "LLM 请求超时: " + e.getMessage(), e);
        } catch (LlmApiException e) {
            throw e;
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            log.error("[LLM] POST {} | error | duration={}ms", url, elapsed, e);
            throw new LlmApiException(LlmApiException.Type.UNKNOWN, "LLM 请求异常: " + e.getMessage(), e);
        }
    }

    public String get(String url, Map<String, String> headers) {
        long start = System.currentTimeMillis();
        try {
            HttpHeaders httpHeaders = new HttpHeaders();
            if (headers != null) {
                headers.forEach(httpHeaders::set);
            }
            HttpEntity<String> entity = new HttpEntity<>(null, httpHeaders);
            ResponseEntity<String> response = healthCheckRestTemplate.exchange(
                    url, HttpMethod.GET, entity, String.class);

            long elapsed = System.currentTimeMillis() - start;
            HttpStatusCode statusCode = response.getStatusCode();
            log.info("[LLM] GET {} | status={} | duration={}ms", url, statusCode.value(), elapsed);

            if (response.getStatusCode().is2xxSuccessful()) {
                return response.getBody();
            }

            throw toException(statusCode.value(), null, response.getBody());
        } catch (ResourceAccessException e) {
            long elapsed = System.currentTimeMillis() - start;
            log.warn("[LLM] GET {} | timeout | duration={}ms", url, elapsed);
            throw new LlmApiException(LlmApiException.Type.TIMEOUT, "连接超时: " + e.getMessage(), e);
        } catch (LlmApiException e) {
            throw e;
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            log.error("[LLM] GET {} | error | duration={}ms", url, elapsed, e);
            throw new LlmApiException(LlmApiException.Type.UNKNOWN, "连接异常: " + e.getMessage(), e);
        }
    }

    public void stream(String url, Map<String, String> headers, String body, LlmStreamCallback callback) {
        long start = System.currentTimeMillis();

        Request.Builder requestBuilder = new Request.Builder()
                .url(url)
                .post(RequestBody.create(body, JSON));

        if (headers != null) {
            headers.forEach(requestBuilder::header);
        }

        Request request = requestBuilder.build();
        CountDownLatch latch = new CountDownLatch(1);

        eventSourceFactory.newEventSource(request, new EventSourceListener() {
            @Override
            public void onOpen(EventSource eventSource, Response response) {
                log.info("[LLM] STREAM {} | status={}", url, response.code());
            }

            @Override
            public void onEvent(EventSource eventSource, String id, String type, String data) {
                callback.onLine(data);
            }

            @Override
            public void onClosed(EventSource eventSource) {
                long elapsed = System.currentTimeMillis() - start;
                log.info("[LLM] STREAM {} | completed | duration={}ms", url, elapsed);
                callback.onComplete();
                latch.countDown();
            }

            @Override
            public void onFailure(EventSource eventSource, Throwable t, Response response) {
                long elapsed = System.currentTimeMillis() - start;
                if (response != null) {
                    log.error("[LLM] STREAM {} | status={} | duration={}ms", url, response.code(), elapsed, t);
                    callback.onError(toException(response.code(), t, null));
                } else {
                    log.error("[LLM] STREAM {} | connection failed | duration={}ms", url, elapsed, t);
                    LlmApiException.Type type = t instanceof SocketTimeoutException
                            ? LlmApiException.Type.TIMEOUT
                            : LlmApiException.Type.UNKNOWN;
                    callback.onError(new LlmApiException(type, "SSE 连接异常: " + t.getMessage(), t));
                }
                latch.countDown();
            }
        });

        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmApiException(LlmApiException.Type.UNKNOWN, "流式请求被中断", e);
        }
    }

    private LlmApiException toException(int httpStatus, Throwable cause, String responseBody) {
        String message = responseBody != null
                ? "HTTP " + httpStatus + ": " + responseBody
                : "HTTP " + httpStatus;
        return switch (httpStatus) {
            case 401, 403 -> new LlmApiException(LlmApiException.Type.AUTH_FAILED, httpStatus, message, cause);
            case 429 -> new LlmApiException(LlmApiException.Type.RATE_LIMITED, httpStatus, message, cause);
            default -> new LlmApiException(LlmApiException.Type.UNKNOWN, httpStatus, message, cause);
        };
    }
}
