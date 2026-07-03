package com.dify.modules.knowledge.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * OpenAI Embedding API 客户端。
 * <p>
 * 使用已配置的 LLM Provider 调用 embedding 模型。
 */
@Component
public class EmbeddingClient {

    private static final String DEFAULT_MODEL = "text-embedding-3-small";
    private static final int DIMENSION = 768;

    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public EmbeddingClient(@Qualifier("standardLlmClient") OkHttpClient httpClient) {
        this.httpClient = httpClient;
    }

    /**
     * 将单条文本向量化。
     */
    public float[] embed(String apiBaseUrl, String apiKey, String text) {
        return embed(apiBaseUrl, apiKey, DEFAULT_MODEL, text);
    }

    /**
     * 将单条文本向量化，指定模型。
     */
    public float[] embed(String apiBaseUrl, String apiKey, String model, String text) {
        String url = apiBaseUrl.replaceAll("/+$", "") + "/embeddings";

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("input", text);
        body.put("dimensions", DIMENSION);

        try {
            String json = objectMapper.writeValueAsString(body);
            Request request = new Request.Builder()
                    .url(url)
                    .post(RequestBody.create(json, MediaType.get("application/json")))
                    .header("Authorization", "Bearer " + apiKey)
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    String respBody = response.body() != null ? response.body().string() : "";
                    throw new BizException(ErrorCode.LLM_SERVICE_UNAVAILABLE,
                            "Embedding API 返回 " + response.code() + ": " + respBody);
                }
                JsonNode root = objectMapper.readTree(response.body().string());
                JsonNode embeddingNode = root.path("data").get(0).path("embedding");
                float[] vec = new float[embeddingNode.size()];
                for (int i = 0; i < vec.length; i++) {
                    vec[i] = (float) embeddingNode.get(i).asDouble();
                }
                return vec;
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.LLM_SERVICE_UNAVAILABLE, "Embedding 调用失败: " + e.getMessage());
        }
    }

    /**
     * 批量向量化（多条文本一次 API 调用）。
     * 返回的 data[] 按 index 字段排序后再映射，不依赖 API 返回顺序。
     */
    public float[][] embedBatch(String apiBaseUrl, String apiKey, String model, String[] texts) {
        String url = apiBaseUrl.replaceAll("/+$", "") + "/embeddings";

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("input", texts);
        body.put("dimensions", DIMENSION);

        try {
            String json = objectMapper.writeValueAsString(body);
            Request request = new Request.Builder()
                    .url(url)
                    .post(RequestBody.create(json, MediaType.get("application/json")))
                    .header("Authorization", "Bearer " + apiKey)
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    throw new BizException(ErrorCode.LLM_SERVICE_UNAVAILABLE,
                            "Embedding API 返回 " + response.code());
                }
                JsonNode root = objectMapper.readTree(response.body().string());
                JsonNode data = root.path("data");

                // 按 index 字段排序，不依赖 API 返回顺序
                java.util.List<JsonNode> sorted = new java.util.ArrayList<>();
                for (JsonNode node : data) sorted.add(node);
                sorted.sort(java.util.Comparator.comparingInt(n -> n.path("index").asInt()));

                float[][] results = new float[sorted.size()][];
                for (int i = 0; i < sorted.size(); i++) {
                    JsonNode emb = sorted.get(i).path("embedding");
                    float[] vec = new float[emb.size()];
                    for (int j = 0; j < vec.length; j++) {
                        vec[j] = (float) emb.get(j).asDouble();
                    }
                    results[i] = vec;
                }
                return results;
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.LLM_SERVICE_UNAVAILABLE, "Embedding 批量调用失败: " + e.getMessage());
        }
    }
}
