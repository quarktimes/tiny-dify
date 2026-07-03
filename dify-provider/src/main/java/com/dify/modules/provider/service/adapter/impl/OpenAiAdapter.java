package com.dify.modules.provider.service.adapter.impl;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.dify.modules.provider.service.adapter.Cancellable;
import com.dify.modules.provider.service.adapter.ProviderAdapter;
import com.dify.modules.provider.service.adapter.StreamCallback;
import com.dify.modules.provider.service.adapter.dto.*;
import com.dify.modules.provider.entity.LlmProviderPo;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class OpenAiAdapter implements ProviderAdapter {

    private final ObjectMapper objectMapper = new ObjectMapper()
            .setSerializationInclusion(JsonInclude.Include.NON_NULL);

    @Override
    public List<String> supportedTypes() {
        return List.of("OPENAI", "DEEPSEEK", "OPENAI_COMPATIBLE");
    }

    // ========== 连通性测试 / 模型列表 ==========

    @Override
    public ConnectionTestResult test(LlmProviderPo provider, OkHttpClient client) {
        long start = System.currentTimeMillis();
        try {
            List<String> models = listModels(provider, client);
            return ConnectionTestResult.ok(System.currentTimeMillis() - start, models.size());
        } catch (Exception e) {
            return ConnectionTestResult.fail(System.currentTimeMillis() - start, e.getMessage());
        }
    }

    private String baseApiUrl(LlmProviderPo provider) {
        String base = provider.getBaseUrl().stripTrailing().replaceAll("/+$", "");
        // baseUrl 可能已是 https://api.deepseek.com/v1，也可能只是 https://api.deepseek.com
        return base.endsWith("/v1") ? base : base + "/v1";
    }

    @Override
    public List<String> listModels(LlmProviderPo provider, OkHttpClient client) {
        String apiKey = decryptApiKey(provider);
        String url = baseApiUrl(provider) + "/models";

        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + apiKey)
                .get()
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new RuntimeException("List models failed: HTTP " + response.code());
            }
            JsonNode root = objectMapper.readTree(response.body().string());
            List<String> models = new ArrayList<>();
            for (JsonNode model : root.path("data")) {
                models.add(model.path("id").asText());
            }
            return models;
        } catch (IOException e) {
            throw new RuntimeException("List models error", e);
        }
    }

    // ========== Chat 同步调用 ==========

    @Override
    public ChatResponse chat(ChatRequest request, LlmProviderPo provider, OkHttpClient client) {
        String apiKey = decryptApiKey(provider);
        String url = baseApiUrl(provider) + "/chat/completions";
        String body = buildRequestBody(request);

        okhttp3.Request httpRequest = new okhttp3.Request.Builder()
                .url(url)
                .post(RequestBody.create(body, MediaType.get("application/json")))
                .header("Authorization", "Bearer " + apiKey)
                .build();

        try (Response response = client.newCall(httpRequest).execute()) {
            if (!response.isSuccessful()) {
                throw new RuntimeException("Chat failed: HTTP " + response.code());
            }
            JsonNode root = objectMapper.readTree(response.body().string());
            return parseChatResponse(root, request.getModel());
        } catch (IOException e) {
            throw new RuntimeException("Chat error", e);
        }
    }

    // ========== Chat 流式调用 ==========

    @Override
    public Cancellable streamChat(ChatRequest request, LlmProviderPo provider,
                                  OkHttpClient client, StreamCallback callback) {
        String apiKey = decryptApiKey(provider);
        String url = baseApiUrl(provider) + "/chat/completions";
        request.setStream(true);
        String requestBody = buildRequestBody(request);

        okhttp3.Request httpRequest = new okhttp3.Request.Builder()
                .url(url)
                .post(RequestBody.create(requestBody, MediaType.get("application/json")))
                .header("Authorization", "Bearer " + apiKey)
                .build();

        Call call = client.newCall(httpRequest);
        call.enqueue(new Callback() {

            @Override
            public void onFailure(Call call, IOException e) {
                callback.onError(e);
            }

            @Override
            public void onResponse(Call call, Response response) {
                int code = response.code();
                if (code != 200) {
                    callback.onError(new RuntimeException("LLM API 返回 " + code));
                    response.close();
                    return;
                }

                StringBuilder fullContent = new StringBuilder();
                List<ToolCall> toolCalls = new ArrayList<>();
                JsonNode lastChunk = null;

                try (ResponseBody body = response.body()) {
                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader(body.byteStream()));

                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (!line.startsWith("data: ")) continue;
                        String data = line.substring(6);
                        if ("[DONE]".equals(data)) break;

                        JsonNode chunk = objectMapper.readTree(data);
                        lastChunk = chunk;
                        JsonNode delta = chunk.path("choices").get(0).path("delta");

                        String token = delta.path("content").asText(null);
                        if (token != null) {
                            fullContent.append(token);
                            callback.onToken(token);
                        }

                        JsonNode toolCallNode = delta.path("tool_calls");
                        accumulateToolCalls(toolCalls, toolCallNode);
                    }

                    ChatResponse chatResponse = new ChatResponse();
                    chatResponse.setContent(fullContent.toString());
                    chatResponse.setToolCalls(toolCalls.isEmpty() ? null : toolCalls);
                    if (lastChunk != null) {
                        chatResponse.setUsage(parseUsage(lastChunk));
                        chatResponse.setFinishReason(parseFinishReason(lastChunk));
                    }
                    chatResponse.setModel(request.getModel());

                    callback.onComplete(chatResponse);

                } catch (Exception e) {
                    callback.onError(e);
                }
            }
        });

        return () -> call.cancel();
    }

    // ========== 内部辅助方法 ==========

    private String decryptApiKey(LlmProviderPo provider) {
        // authConfig 由 EncryptedMapTypeHandler 自动解密
        Map<String, String> auth = provider.getAuthConfig();
        if (auth != null) {
            for (String key : new String[]{"api_key", "apiKey", "API_KEY"}) {
                if (auth.containsKey(key)) {
                    return auth.get(key);
                }
            }
        }
        return "";
    }

    private String buildRequestBody(ChatRequest request) {
        try {
            return objectMapper.writeValueAsString(request);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("序列化请求失败", e);
        }
    }

    private ChatResponse parseChatResponse(JsonNode root, String model) {
        ChatResponse resp = new ChatResponse();
        resp.setModel(model);
        JsonNode choice = root.path("choices").get(0);
        if (choice != null) {
            JsonNode message = choice.path("message");
            resp.setContent(message.path("content").asText(null));
            resp.setFinishReason(choice.path("finish_reason").asText());

            JsonNode toolCallsNode = message.path("tool_calls");
            if (!toolCallsNode.isNull() && toolCallsNode.isArray()) {
                List<ToolCall> toolCalls = new ArrayList<>();
                for (JsonNode tc : toolCallsNode) {
                    ToolCall toolCall = new ToolCall();
                    toolCall.setId(tc.path("id").asText());
                    toolCall.setFunctionName(tc.path("function").path("name").asText());
                    toolCall.setArguments(tc.path("function").path("arguments").asText());
                    toolCalls.add(toolCall);
                }
                resp.setToolCalls(toolCalls);
            }
        }
        parseAndSetUsage(root, resp);
        return resp;
    }

    private void parseAndSetUsage(JsonNode root, ChatResponse resp) {
        JsonNode usageNode = root.path("usage");
        if (usageNode.isNull() || usageNode.isMissingNode()) return;
        TokenUsage usage = new TokenUsage();
        usage.setInputTokens(usageNode.path("prompt_tokens").asInt());
        usage.setOutputTokens(usageNode.path("completion_tokens").asInt());
        resp.setUsage(usage);
    }

    private TokenUsage parseUsage(JsonNode chunk) {
        JsonNode usageNode = chunk.path("usage");
        if (usageNode.isNull() || usageNode.isMissingNode()) return null;
        TokenUsage usage = new TokenUsage();
        usage.setInputTokens(usageNode.path("prompt_tokens").asInt());
        usage.setOutputTokens(usageNode.path("completion_tokens").asInt());
        return usage;
    }

    private String parseFinishReason(JsonNode chunk) {
        JsonNode choices = chunk.path("choices");
        if (choices.isArray() && choices.size() > 0) {
            return choices.get(0).path("finish_reason").asText(null);
        }
        return null;
    }

    private void accumulateToolCalls(List<ToolCall> toolCalls, JsonNode toolCallNode) {
        if (toolCallNode == null || toolCallNode.isNull() || !toolCallNode.isArray()) return;
        for (JsonNode tc : toolCallNode) {
            int index = tc.path("index").asInt(0);
            String id = tc.path("id").asText(null);
            JsonNode fn = tc.path("function");

            while (toolCalls.size() <= index) {
                toolCalls.add(new ToolCall());
            }
            ToolCall existing = toolCalls.get(index);
            if (id != null) {
                existing.setId(id);
            }
            if (!fn.path("name").isNull()) {
                existing.setFunctionName(fn.path("name").asText());
            }
            if (!fn.path("arguments").isNull()) {
                String argDelta = fn.path("arguments").asText();
                existing.setArguments(existing.getArguments() == null
                        ? argDelta : existing.getArguments() + argDelta);
            }
        }
    }
}
