package com.dify.modules.workflow.service.engine.executor;

import com.dify.modules.provider.service.adapter.ProviderAdapter;
import com.dify.modules.provider.service.adapter.ProviderAdapterFactory;
import com.dify.modules.provider.service.adapter.dto.ChatMessage;
import com.dify.modules.provider.service.adapter.dto.ChatRequest;
import com.dify.modules.provider.service.adapter.dto.ChatResponse;
import com.dify.modules.provider.service.adapter.dto.ToolCall;
import com.dify.modules.provider.entity.LlmModelPo;
import com.dify.modules.provider.entity.LlmProviderPo;
import com.dify.modules.provider.mapper.LlmModelMapper;
import com.dify.modules.provider.mapper.LlmProviderMapper;
import com.dify.modules.workflow.service.engine.executor.NodeConfigDef.LlmNodeConfig;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * LLM 节点执行器。
 * <p>
 * 加载 LlmNodeConfig → 查 t_llm_model 获取模型编码 → 查 t_llm_provider 获取供应商配置 →
 * 通过 ProviderAdapterFactory 获取适配器 → 同步调 LLM（非流式） → 结果写入上下文变量。
 * <p>
 * 如果上下文中有 MCP tool definitions，会一并传给 LLM，并在 LLM 返回 tool_calls 时
 * 执行工具并将结果重新喂给 LLM，最终输出文本内容。
 */
@Slf4j
@Component("workflowLlmNodeExecutor")
public class LlmNodeExecutor implements NodeExecutor {

    private final LlmModelMapper modelMapper;
    private final LlmProviderMapper providerMapper;
    private final ProviderAdapterFactory adapterFactory;
    private final OkHttpClient standardClient;

    public LlmNodeExecutor(LlmModelMapper modelMapper,
                           LlmProviderMapper providerMapper,
                           ProviderAdapterFactory adapterFactory,
                           @Qualifier("standardLlmClient") OkHttpClient standardClient) {
        this.modelMapper = modelMapper;
        this.providerMapper = providerMapper;
        this.adapterFactory = adapterFactory;
        this.standardClient = standardClient;
    }

    @Override
    public String nodeType() {
        return "LLM";
    }

    @Override
    public void execute(WorkflowNode node, NodeConfigDef config, ExecutionContext ctx) throws Exception {
        LlmNodeConfig llmConfig = (LlmNodeConfig) config;

        // 1. 加载模型配置（按 modelCode 查询）
        String modelCode = llmConfig.model();
        LlmModelPo model = modelMapper.selectOne(
                Wrappers.<LlmModelPo>lambdaQuery()
                        .eq(LlmModelPo::getModelCode, modelCode)
                        .eq(LlmModelPo::getDeleted, 0)
                        .last("LIMIT 1"));
        if (model == null) {
            throw new IllegalArgumentException("模型不存在: " + modelCode);
        }

        // 2. 加载供应商配置
        LlmProviderPo provider = providerMapper.selectById(model.getProviderId());
        if (provider == null) {
            throw new IllegalArgumentException("供应商配置不存在: providerId=" + model.getProviderId());
        }

        // 3. 获取适配器
        ProviderAdapter adapter = adapterFactory.getAdapter(provider.getProviderType().name());

        // 4. 构建请求
        String prompt = ctx.resolve(llmConfig.prompt());

        ChatRequest request = new ChatRequest();
        request.setModel(model.getModelCode());
        request.setMessages(new ArrayList<>());

        ChatMessage sysMsg = new ChatMessage();
        sysMsg.setRole("system");
        sysMsg.setContent(prompt);
        request.getMessages().add(sysMsg);

        // 加入对话历史（如果未设置 skipHistory）
        if (!llmConfig.skipHistory()) {
            List<ChatMessage> chatHistory = ctx.getChatHistory();
            if (chatHistory != null) {
                request.getMessages().addAll(chatHistory);
            }
        }

        ChatMessage userMsg = new ChatMessage();
        userMsg.setRole("user");
        userMsg.setContent(ctx.getUserMessage());
        request.getMessages().add(userMsg);

        // 5. 加入 MCP tool definitions（skipHistory 时也不传工具，避免影响分类）
        List<Map<String, Object>> tools = ctx.getTools();
        Function<ToolCall, String> toolExecutor = ctx.getToolExecutor();
        boolean hasTools = !llmConfig.skipHistory() && tools != null && !tools.isEmpty() && toolExecutor != null;
        if (hasTools) {
            request.setTools(tools);
        }

        // 6. 同步调用 LLM
        long startTime = System.currentTimeMillis();
        ChatResponse response = adapter.chat(request, provider, standardClient);
        int toolRounds = 0;

        // 7. 处理 tool calls 循环（最多 5 轮）
        while (hasTools && response.getToolCalls() != null
                && !response.getToolCalls().isEmpty() && toolRounds < 5) {
            toolRounds++;

            ChatMessage assistantMsg = new ChatMessage();
            assistantMsg.setRole("assistant");
            assistantMsg.setContent(response.getContent());
            assistantMsg.setToolCalls(response.getToolCalls());
            request.getMessages().add(assistantMsg);

            for (ToolCall tc : response.getToolCalls()) {
                log.info("[workflow] LLM node '{}' executing tool: name={}, args={}",
                        node.getName(), tc.getFunctionName(), tc.getArguments());
                long t = System.currentTimeMillis();
                String toolResult = toolExecutor.apply(tc);
                long elapsed = System.currentTimeMillis() - t;
                String preview = toolResult.length() > 120 ? toolResult.substring(0, 120) + "…" : toolResult;
                log.info("[workflow] LLM node '{}' tool result: tool={}, elapsed={}ms, result={}",
                        node.getName(), tc.getFunctionName(), elapsed, preview);

                ChatMessage toolMsg = new ChatMessage();
                toolMsg.setRole("tool");
                toolMsg.setToolCallId(tc.getId());
                toolMsg.setContent(toolResult);
                request.getMessages().add(toolMsg);
            }

            response = adapter.chat(request, provider, standardClient);
        }

        long elapsed = System.currentTimeMillis() - startTime;

        String content = response.getContent() != null ? response.getContent() : "";
        ctx.set(node.getNodeKey(), llmConfig.outputVariable(), content);

        log.info("[workflow] LLM node '{}' done, output={}, toolRounds={}, elapsed={}ms",
                node.getName(), llmConfig.outputVariable(), toolRounds, elapsed);
    }
}
