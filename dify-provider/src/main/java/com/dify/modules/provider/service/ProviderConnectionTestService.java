package com.dify.modules.provider.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.dify.common.http.LlmApiException;
import com.dify.common.http.LlmHttpClient;
import com.dify.modules.provider.dto.ConnectionTestResult;
import com.dify.modules.provider.entity.LlmProviderPo;
import com.dify.modules.provider.entity.ProviderType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProviderConnectionTestService {

    private final LlmHttpClient llmHttpClient;
    private final ObjectMapper objectMapper;

    public ConnectionTestResult test(LlmProviderPo provider) {
        long start = System.currentTimeMillis();
        try {
            return switch (provider.getProviderType()) {
                case OPENAI, DEEPSEEK, AZURE_OPENAI, GEMINI -> testOpenAiCompatible(provider);
                case CLAUDE -> testAnthropic(provider);
                case OLLAMA -> testOllama(provider);
            };
        } catch (LlmApiException e) {
            long elapsed = System.currentTimeMillis() - start;
            String message = switch (e.getType()) {
                case TIMEOUT -> "连接超时";
                case AUTH_FAILED -> "认证失败（HTTP " + e.getHttpStatus() + "）";
                case RATE_LIMITED -> "请求被限流";
                case UNKNOWN -> "连接异常: " + e.getMessage();
            };
            return ConnectionTestResult.fail(elapsed, message);
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            log.error("[HealthCheck] unexpected error for provider {}: {}", provider.getId(), e.getMessage(), e);
            return ConnectionTestResult.fail(elapsed, "未知错误: " + e.getMessage());
        }
    }

    private String baseApiUrl(LlmProviderPo provider) {
        String base = provider.getBaseUrl().stripTrailing().replaceAll("/+$", "");
        return base.endsWith("/v1") ? base : base + "/v1";
    }

    private ConnectionTestResult testOpenAiCompatible(LlmProviderPo provider) throws Exception {
        String url = baseApiUrl(provider) + "/models";
        String apiKey = provider.getAuthConfig() != null ? provider.getAuthConfig().get("api_key") : "";

        long start = System.currentTimeMillis();
        String response = llmHttpClient.get(url, Map.of("Authorization", "Bearer " + apiKey));
        long elapsed = System.currentTimeMillis() - start;

        JsonNode root = objectMapper.readTree(response);
        JsonNode data = root.get("data");
        int modelCount = data != null && data.isArray() ? data.size() : 0;

        return ConnectionTestResult.ok(elapsed, modelCount);
    }

    private ConnectionTestResult testAnthropic(LlmProviderPo provider) throws Exception {
        String url = baseApiUrl(provider) + "/models";
        String apiKey = provider.getAuthConfig() != null ? provider.getAuthConfig().get("api_key") : "";
        String apiVersion = provider.getAuthConfig() != null
                ? provider.getAuthConfig().getOrDefault("api_version", "2023-06-01")
                : "2023-06-01";

        long start = System.currentTimeMillis();
        String response = llmHttpClient.get(url, Map.of(
                "x-api-key", apiKey,
                "anthropic-version", apiVersion
        ));
        long elapsed = System.currentTimeMillis() - start;

        JsonNode root = objectMapper.readTree(response);
        JsonNode data = root.get("data");
        int modelCount = data != null && data.isArray() ? data.size() : 0;

        return ConnectionTestResult.ok(elapsed, modelCount);
    }

    private ConnectionTestResult testOllama(LlmProviderPo provider) throws Exception {
        String url = provider.getBaseUrl() + "/api/tags";

        long start = System.currentTimeMillis();
        String response = llmHttpClient.get(url, Map.of());
        long elapsed = System.currentTimeMillis() - start;

        JsonNode root = objectMapper.readTree(response);
        JsonNode models = root.get("models");
        int modelCount = models != null && models.isArray() ? models.size() : 0;

        return ConnectionTestResult.ok(elapsed, modelCount);
    }
}
