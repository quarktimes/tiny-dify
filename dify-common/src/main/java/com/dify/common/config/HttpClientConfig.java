package com.dify.common.config;

import okhttp3.ConnectionPool;
import okhttp3.OkHttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * OkHttpClient 配置。
 * <p>
 * standardLlmClient — 非流式 LLM 调用，有 readTimeout
 * streamLlmClient  — 流式 SSE 调用，readTimeout=0（SSE 不能有读超时）
 */
@Configuration
public class HttpClientConfig {

    @Bean("standardLlmClient")
    public OkHttpClient standardLlmClient() {
        return new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .connectionPool(new ConnectionPool(20, 5, TimeUnit.MINUTES))
                .build();
    }

    @Bean("streamLlmClient")
    public OkHttpClient streamLlmClient() {
        return new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
    }
}
