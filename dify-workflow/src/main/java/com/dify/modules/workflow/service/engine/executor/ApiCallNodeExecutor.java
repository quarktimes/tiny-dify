package com.dify.modules.workflow.service.engine.executor;

import com.dify.common.http.LlmHttpClient;
import com.dify.modules.workflow.service.engine.executor.NodeConfigDef.ApiCallConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * API 调用节点执行器。
 * <p>
 * 解析 ApiCallConfig（url、method、headers、body），
 * 通过 LlmHttpClient 发起 HTTP 请求，响应体写入上下文变量。
 */
@Slf4j
@Component
public class ApiCallNodeExecutor implements NodeExecutor {

    private final LlmHttpClient llmHttpClient;

    public ApiCallNodeExecutor(LlmHttpClient llmHttpClient) {
        this.llmHttpClient = llmHttpClient;
    }

    @Override
    public String nodeType() {
        return "API_CALL";
    }

    @Override
    public void execute(WorkflowNode node, NodeConfigDef config, ExecutionContext ctx) throws Exception {
        ApiCallConfig apiConfig = (ApiCallConfig) config;

        // 1. 解析模板变量
        String url = ctx.resolve(apiConfig.url());
        String body = apiConfig.body() != null ? ctx.resolve(apiConfig.body()) : null;

        Map<String, String> headers = new LinkedHashMap<>();
        if (apiConfig.headers() != null) {
            for (Map.Entry<String, String> e : apiConfig.headers().entrySet()) {
                headers.put(e.getKey(), ctx.resolve(e.getValue()));
            }
        }

        // 2. 发起 HTTP 请求
        String method = apiConfig.method() != null ? apiConfig.method().toUpperCase() : "GET";
        String responseBody;

        long startTime = System.currentTimeMillis();
        try {
            responseBody = switch (method) {
                case "GET" -> llmHttpClient.get(url, headers);
                case "POST" -> llmHttpClient.post(url, headers, body);
                default -> throw new IllegalArgumentException("不支持的 HTTP 方法: " + method);
            };
        } catch (Exception e) {
            log.error("[workflow] API call failed: node={}, url={}", node.getName(), url, e);
            throw e;
        }

        long elapsed = System.currentTimeMillis() - startTime;
        ctx.set(node.getNodeKey(), apiConfig.outputVariable(), responseBody);

        log.info("[workflow] API call node '{}' done, method={}, url={}, elapsed={}ms",
                node.getName(), method, url, elapsed);
    }
}
