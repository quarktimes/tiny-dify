package com.dify.common.log;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.UUID;

@Slf4j
public class RequestLogInterceptor implements HandlerInterceptor {

    private static final String START_TIME = "_reqStartTime";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        MDC.put("traceId", UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        request.setAttribute(START_TIME, System.currentTimeMillis());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        try {
            long start = (long) request.getAttribute(START_TIME);
            long duration = System.currentTimeMillis() - start;
            String method = request.getMethod();
            String path = getRequestPath(request);
            int status = response.getStatus();

            if (duration > 1000) {
                log.warn("[SLOW] {} {} status={} duration={}ms", method, path, status, duration);
            } else {
                log.info("{} {} status={} duration={}ms", method, path, status, duration);
            }
        } finally {
            MDC.clear();
        }
    }

    private static String getRequestPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String query = request.getQueryString();
        return query != null ? uri + "?" + query : uri;
    }
}
