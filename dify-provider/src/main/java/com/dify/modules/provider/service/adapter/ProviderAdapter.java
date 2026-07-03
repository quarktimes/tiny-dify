package com.dify.modules.provider.service.adapter;

import com.dify.modules.provider.service.adapter.dto.ChatRequest;
import com.dify.modules.provider.service.adapter.dto.ChatResponse;
import com.dify.modules.provider.entity.LlmProviderPo;
import okhttp3.OkHttpClient;

import java.util.List;

/**
 * Provider 适配器接口。
 * <p>
 * 每种 LLM 供应商实现一个 Adapter，通过 ProviderAdapterFactory 按类型路由。
 * 职责：连通性测试、模型列表同步、Chat 调用（同步 + 流式）。
 */
public interface ProviderAdapter {

    /** 该 Adapter 支持的供应商类型（全大写），如 ["OPENAI", "DEEPSEEK"] */
    List<String> supportedTypes();

    /** 连通性测试 */
    ConnectionTestResult test(LlmProviderPo provider, OkHttpClient client);

    /** 拉取模型列表 */
    List<String> listModels(LlmProviderPo provider, OkHttpClient client);

    // ========== Chat ==========

    /**
     * 非流式 Chat 调用。
     * 阻塞等待完整响应，适用于不需要打字机效果的场景（如工具调用、摘要生成）。
     */
    ChatResponse chat(ChatRequest request, LlmProviderPo provider, OkHttpClient client);

    /**
     * 流式 Chat 调用。
     * 通过 callback 逐片段返回 token/tool_call，HTTP 线程立即返回不阻塞。
     * 流结束后 callback.onComplete() 被调用，异常时 callback.onError()。
     *
     * @return Cancellable，可在客户端断开或超时时取消正在进行的 LLM 调用
     */
    Cancellable streamChat(ChatRequest request, LlmProviderPo provider, OkHttpClient client,
                           StreamCallback callback);

    /**
     * 非流式 Chat 调用的结果。
     */
    class ConnectionTestResult {
        private boolean success;
        private long latencyMs;
        private int modelCount;
        private String errorMessage;

        public boolean isSuccess() { return success; }
        public long getLatencyMs() { return latencyMs; }
        public int getModelCount() { return modelCount; }
        public String getErrorMessage() { return errorMessage; }

        public static ConnectionTestResult ok(long latencyMs, int modelCount) {
            ConnectionTestResult r = new ConnectionTestResult();
            r.success = true;
            r.latencyMs = latencyMs;
            r.modelCount = modelCount;
            return r;
        }

        public static ConnectionTestResult fail(String errorMessage) {
            return fail(0, errorMessage);
        }

        public static ConnectionTestResult fail(long latencyMs, String errorMessage) {
            ConnectionTestResult r = new ConnectionTestResult();
            r.success = false;
            r.latencyMs = latencyMs;
            r.modelCount = 0;
            r.errorMessage = errorMessage;
            return r;
        }
    }
}
