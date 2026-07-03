package com.dify.modules.chat.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import com.dify.modules.agent.service.AgentService;
import com.dify.modules.agent.dto.AgentDetailResponse;
import com.dify.modules.chat.service.ChatMessageWriter;
import com.dify.modules.chat.service.ChatService;
import com.dify.modules.chat.entity.ChatMessagePo;
import com.dify.modules.chat.entity.ChatSessionPo;
import com.dify.modules.chat.mapper.ChatMessageMapper;
import com.dify.modules.chat.mapper.ChatSessionMapper;
import com.dify.modules.chat.service.ToolExecutor;
import com.dify.modules.mcp.service.McpClientService;
import com.dify.modules.mcp.service.McpServerService;
import com.dify.modules.mcp.dto.McpToolVo;
import com.dify.modules.workflow.service.engine.WorkflowExecutionEngine;
import com.dify.modules.knowledge.service.KnowledgeService;
import com.dify.modules.knowledge.config.KnowledgeProperties;
import com.dify.modules.knowledge.service.EmbeddingClient;
import com.dify.modules.knowledge.repository.VectorRepository;
import com.dify.modules.provider.service.adapter.Cancellable;
import com.dify.modules.provider.service.adapter.ProviderAdapter;
import com.dify.modules.provider.service.adapter.StreamCallback;
import com.dify.modules.provider.service.adapter.dto.ChatMessage;
import com.dify.modules.provider.service.adapter.dto.ChatRequest;
import com.dify.modules.provider.service.adapter.dto.ChatResponse;
import com.dify.modules.provider.service.adapter.dto.ToolCall;
import com.dify.modules.provider.service.ProviderService;
import com.dify.modules.provider.entity.LlmProviderPo;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ChatServiceImpl implements ChatService {

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final ChatMessageWriter messageWriter;
    private final AgentService agentService;
    private final ProviderService providerService;
    private final KnowledgeService knowledgeService;
    private final EmbeddingClient embeddingClient;
    private final VectorRepository vectorRepository;
    private final KnowledgeProperties knowledgeProperties;
    private final OkHttpClient streamClient;
    private final OkHttpClient standardClient;
    private final Map<String, ProviderAdapter> adapterMap;
    private final List<ToolExecutor> toolExecutors;
    private final WorkflowExecutionEngine workflowExecutionEngine;
    private final ThreadPoolExecutor llmExecutor;
    private final McpServerService mcpServerService;
    private final McpClientService mcpClientService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ChatServiceImpl(ChatSessionMapper sessionMapper,
                           ChatMessageMapper messageMapper,
                           ChatMessageWriter messageWriter,
                           AgentService agentService,
                           ProviderService providerService,
                           @Qualifier("streamLlmClient") OkHttpClient streamClient,
                           @Qualifier("standardLlmClient") OkHttpClient standardClient,
                           List<ProviderAdapter> adapters,
                           List<ToolExecutor> toolExecutors,
                           WorkflowExecutionEngine workflowExecutionEngine,
                           @Qualifier("llmExecutor") ThreadPoolExecutor llmExecutor,
                           KnowledgeService knowledgeService,
                           EmbeddingClient embeddingClient,
                           VectorRepository vectorRepository,
                           KnowledgeProperties knowledgeProperties,
                           McpServerService mcpServerService,
                           McpClientService mcpClientService) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
        this.messageWriter = messageWriter;
        this.agentService = agentService;
        this.providerService = providerService;
        this.streamClient = streamClient;
        this.standardClient = standardClient;
        this.adapterMap = adapters.stream()
                .flatMap(a -> a.supportedTypes().stream().map(t -> Map.entry(t, a)))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a));
        this.toolExecutors = toolExecutors;
        this.workflowExecutionEngine = workflowExecutionEngine;
        this.llmExecutor = llmExecutor;
        this.knowledgeService = knowledgeService;
        this.embeddingClient = embeddingClient;
        this.vectorRepository = vectorRepository;
        this.knowledgeProperties = knowledgeProperties;
        this.mcpServerService = mcpServerService;
        this.mcpClientService = mcpClientService;
    }

    @Override
    public ChatSessionPo createSession(Long agentId) {
        AgentDetailResponse agent = agentService.getDetail(agentId);
        ChatSessionPo session = new ChatSessionPo();
        session.setAgentId(agentId);
        session.setTitle(agent.getName());
        sessionMapper.insert(session);
        return session;
    }

    @Override
    public SseEmitter sendMessage(Long sessionId, Long agentId, String content) {
        if (content == null || content.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "消息内容不能为空");
        }

        // ─── 1. 确定会话和 Agent ───
        Long resolvedSessionId;
        AgentDetailResponse agent;
        if (sessionId == null) {
            if (agentId == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "新建会话时必须提供 agentId");
            }
            agent = agentService.getDetail(agentId);
            ChatSessionPo session = new ChatSessionPo();
            session.setAgentId(agentId);
            session.setTitle(agent.getName());
            sessionMapper.insert(session);
            resolvedSessionId = session.getId();
        } else {
            ChatSessionPo session = sessionMapper.selectById(sessionId);
            if (session == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "会话不存在");
            }
            agent = agentService.getDetail(session.getAgentId());
            resolvedSessionId = sessionId;
        }

        // ─── 2. 获取 Provider 和 Adapter ───
        LlmProviderPo provider = providerService.getById(agent.getProviderId());
        if (provider == null || !Boolean.TRUE.equals(provider.getEnabled())) {
            throw new BizException(ErrorCode.PROVIDER_NOT_FOUND);
        }
        ProviderAdapter adapter = getAdapter(provider.getProviderType().name());

        // ─── 3. 保存用户消息 ───
        ChatMessagePo userMsg = messageWriter.saveUserMessage(resolvedSessionId, content);

        // ─── 4. 第一条消息时将会话标题设为用户消息内容 ───
        long msgCount = messageMapper.selectCount(
                Wrappers.<ChatMessagePo>lambdaQuery()
                        .eq(ChatMessagePo::getSessionId, resolvedSessionId)
                        .eq(ChatMessagePo::getDeleted, 0));
        if (msgCount <= 1) {
            String title = content.length() > 28 ? content.substring(0, 28) + "…" : content;
            title = title.replace("\n", " ").replace("\r", " ").trim();
            sessionMapper.update(null,
                    Wrappers.<ChatSessionPo>lambdaUpdate()
                            .set(ChatSessionPo::getTitle, title)
                            .eq(ChatSessionPo::getId, resolvedSessionId));
        }

        // ─── 5. 工作流执行（Agent 绑定工作流时走此路径） ───
        if (agent.getWorkflowId() != null) {
            long timeout = Math.max(60_000L, agent.getMaxTokens() * 150L + 30_000L);
            SseEmitter emitter = new SseEmitter(timeout);
            sendMetaEvent(emitter, resolvedSessionId, userMsg.getId());

            emitter.onTimeout(() -> {
                log.warn("[chat] workflow timeout, sessionId={}", resolvedSessionId);
                messageWriter.markMessageInterrupted(userMsg.getId());
            });

            // 加载 MCP 工具（如果有绑定）
            List<McpToolVo> boundTools = loadAgentMcpTools(agent);
            List<Map<String, Object>> toolDefs = boundTools.isEmpty() ? null
                    : buildMcpToolDefinitions(boundTools);
            if (!boundTools.isEmpty()) {
                log.info("[chat] workflow with tools: sessionId={}, tools={}",
                        resolvedSessionId,
                        boundTools.stream().map(McpToolVo::getName).collect(Collectors.toList()));
            }

            Map<String, McpToolVo> toolMap = boundTools.isEmpty() ? Collections.emptyMap()
                    : boundTools.stream().collect(Collectors.toMap(McpToolVo::getName, Function.identity()));

            // 加载对话历史
            List<ChatMessage> chatHistory = loadWorkflowChatHistory(agent, resolvedSessionId);

            llmExecutor.submit(() -> {
                try {
                    long startTime = System.currentTimeMillis();
                    String result = workflowExecutionEngine.execute(
                            agent.getWorkflowId(), content, toolDefs,
                            tc -> executeMcpTool(tc, toolMap),
                            chatHistory);
                    long elapsed = System.currentTimeMillis() - startTime;

                    ChatResponse response = new ChatResponse();
                    response.setContent(result);
                    response.setFinishReason("stop");

                    streamWorkflowResult(emitter, response, resolvedSessionId, startTime);
                } catch (BizException e) {
                    log.warn("[chat] workflow biz error: {}", e.getMessage());
                    try {
                        emitter.send(SseEmitter.event().name("error").data(e.getMessage()));
                        emitter.complete();
                    } catch (IOException ioe) { log.debug("SSE send failed, client may have disconnected", ioe); }
                } catch (Exception e) {
                    log.error("[chat] workflow error", e);
                    try {
                        emitter.send(SseEmitter.event().name("error").data("工作流执行异常: " + e.getMessage()));
                        emitter.completeWithError(e);
                    } catch (IOException ioe) { log.debug("SSE send failed, client may have disconnected", ioe); }
                }
            });

            return emitter;
        }

        // ─── 6. 构建 ChatRequest（非工作流路径） ───
        ChatRequest chatRequest = buildChatRequest(agent, resolvedSessionId, content);

        // 加载 Agent 绑定的 MCP 工具
        List<McpToolVo> boundMcpTools = loadAgentMcpTools(agent);
        boolean hasMcpTools = !boundMcpTools.isEmpty();
        if (hasMcpTools) {
            chatRequest.setTools(buildMcpToolDefinitions(boundMcpTools));
        } else {
            chatRequest.setTools(buildToolDefinitions());
        }

        // ─── 7. 创建 SseEmitter ───
        long timeout = Math.max(60_000L, agent.getMaxTokens() * 150L + 30_000L);
        SseEmitter emitter = new SseEmitter(timeout);

        // ─── 8. 发送 meta 事件 ───
        sendMetaEvent(emitter, resolvedSessionId, userMsg.getId());

        // ─── 9. LLM 调用 ───
        long startTime = System.currentTimeMillis();

        if (hasMcpTools) {
            handleMcpToolFlow(emitter, chatRequest, adapter, provider,
                    resolvedSessionId, userMsg, startTime, boundMcpTools);
        } else {
            // ─── 原有工具调用流程（工具列表为空时完全一致） ───
            try {
                ChatResponse response = adapter.chat(chatRequest, provider, standardClient);

                int toolRound = 0;
                while (response.getToolCalls() != null && !response.getToolCalls().isEmpty()
                        && toolRound < 5) {
                    toolRound++;

                    ChatMessage assistantMsg = new ChatMessage();
                    assistantMsg.setRole("assistant");
                    assistantMsg.setContent(response.getContent());
                    assistantMsg.setToolCalls(response.getToolCalls());
                    chatRequest.getMessages().add(assistantMsg);

                    for (ToolCall tc : response.getToolCalls()) {
                        log.info("[chat] executing tool: sessionId={}, tool={}, args={}",
                                resolvedSessionId, tc.getFunctionName(), tc.getArguments());
                        long t = System.currentTimeMillis();
                        String toolResult = executeTool(tc);
                        long elapsed = System.currentTimeMillis() - t;
                        String preview = toolResult.length() > 120 ? toolResult.substring(0, 120) + "…" : toolResult;
                        log.info("[chat] tool result: sessionId={}, tool={}, elapsed={}ms, result={}",
                                resolvedSessionId, tc.getFunctionName(), elapsed, preview);

                        ChatMessage toolMsg = new ChatMessage();
                        toolMsg.setRole("tool");
                        toolMsg.setToolCallId(tc.getId());
                        toolMsg.setContent(toolResult);
                        chatRequest.getMessages().add(toolMsg);
                    }

                    response = adapter.chat(chatRequest, provider, standardClient);
                }

                if (response.getContent() != null && !response.getContent().isBlank()) {
                    streamFinalResponse(emitter, chatRequest, adapter, provider,
                            resolvedSessionId, userMsg, response, startTime);
                } else {
                    long elapsed = System.currentTimeMillis() - startTime;
                    messageWriter.saveAssistantMessage(resolvedSessionId, response, elapsed);
                    emitter.send(SseEmitter.event().name("done").data(response));
                    emitter.complete();
                }
            } catch (Exception e) {
                log.error("[chat] sendMessage error, sessionId={}", resolvedSessionId, e);
                try {
                    emitter.send(SseEmitter.event().name("error").data(
                            e.getMessage() != null ? e.getMessage() : "系统内部错误"));
                    emitter.completeWithError(e);
                } catch (IOException ioe) { log.debug("SSE send failed, client may have disconnected", ioe); }
            }
        }

        // ─── 10. 超时回调 ───
        emitter.onTimeout(() -> {
            log.warn("[chat] SseEmitter timeout, sessionId={}", resolvedSessionId);
            messageWriter.markMessageInterrupted(userMsg.getId());
        });

        return emitter;
    }

    /**
     * 流式输出最终 LLM 响应。
     * 用 streamChat 逐 token 发送到前端。
     */
    private void streamFinalResponse(SseEmitter emitter, ChatRequest request,
                                      ProviderAdapter adapter, LlmProviderPo provider,
                                      Long sessionId, ChatMessagePo userMsg,
                                      ChatResponse firstResponse, long startTime) {
        AtomicReference<Cancellable> cancelRef = new AtomicReference<>();
        StringBuilder fullContent = new StringBuilder(firstResponse.getContent());

        // 先把第一条响应的内容作为第一个 token 发送
        try {
            emitter.send(SseEmitter.event().name("token").data(firstResponse.getContent()));
        } catch (IOException e) {
            return;
        }

        StreamCallback callback = new StreamCallback() {
            @Override
            public void onToken(String token) {
                fullContent.append(token);
                try {
                    emitter.send(SseEmitter.event().name("token").data(token));
                } catch (IOException e) {
                    Cancellable c = cancelRef.get();
                    if (c != null) c.cancel();
                }
            }

            @Override
            public void onToolCall(ToolCall toolCall) {
                try {
                    emitter.send(SseEmitter.event().name("tool_call").data(toolCall));
                } catch (IOException ioe) { log.debug("SSE send failed, client may have disconnected", ioe); }
            }

            @Override
            public void onComplete(ChatResponse response) {
                try {
                    long elapsed = System.currentTimeMillis() - startTime;
                    response.setContent(fullContent.toString());
                    messageWriter.saveAssistantMessage(sessionId, response, elapsed);
                    emitter.send(SseEmitter.event().name("done").data(response));
                    emitter.complete();
                } catch (IOException e) {
                    log.warn("[chat] onComplete send failed, sessionId={}", sessionId, e);
                }
            }

            @Override
            public void onError(Throwable error) {
                try {
                    log.error("[chat] LLM stream error, sessionId={}", sessionId, error);
                    emitter.send(SseEmitter.event().name("error").data(error.getMessage()));
                    emitter.completeWithError(error);
                } catch (IOException e) {
                    log.warn("[chat] onError send failed, sessionId={}", sessionId, e);
                }
            }
        };

        Cancellable cancellable = adapter.streamChat(request, provider, streamClient, callback);
        cancelRef.set(cancellable);
    }

    /**
     * 将工作流执行结果按字符块流式输出（打字效果）。
     * 工作流路径是同步执行的，一次性拿到完整结果，这里拆成小块模拟流式输出。
     */
    private void streamWorkflowResult(SseEmitter emitter, ChatResponse response,
                                       Long sessionId, long startTime) {
        String content = response.getContent();
        long elapsed = System.currentTimeMillis() - startTime;

        if (content == null || content.isBlank()) {
            try {
                messageWriter.saveAssistantMessage(sessionId, response, elapsed);
                emitter.send(SseEmitter.event().name("done").data(response));
                emitter.complete();
            } catch (IOException ioe) { log.debug("SSE send failed, client may have disconnected", ioe); }
            return;
        }

        // 拆成小块发送，模拟打字效果（中英文都适用）
        int chunkSize = 5;
        int len = content.length();
        int pos = 0;
        while (pos < len) {
            int end = Math.min(pos + chunkSize, len);
            // 英文尽量在单词边界断开
            if (end < len) {
                int breakAt = content.indexOf(' ', end - chunkSize);
                if (breakAt > pos && breakAt <= end) {
                    end = breakAt + 1;
                } else {
                    breakAt = content.indexOf(' ', end);
                    if (breakAt > pos + chunkSize && breakAt < pos + chunkSize * 3) {
                        end = breakAt + 1;
                    }
                }
            }
            String chunk = content.substring(pos, Math.min(end, len));
            pos = end;
            try {
                emitter.send(SseEmitter.event().name("token").data(chunk));
            } catch (IOException e) {
                log.warn("[chat] workflow token send failed at pos {}/{}", pos, len);
                return;
            }
        }

        messageWriter.saveAssistantMessage(sessionId, response, elapsed);
        try {
            emitter.send(SseEmitter.event().name("done").data(response));
            emitter.complete();
        } catch (IOException e) {
            log.warn("[chat] workflow done send failed", e);
        }
    }

    /**
     * 加载工作流路径的对话历史。
     */
    private List<ChatMessage> loadWorkflowChatHistory(AgentDetailResponse agent, Long sessionId) {
        int turns = agent.getMaxContextTurns() != null ? agent.getMaxContextTurns() : 20;
        int limit = turns * 2;
        if (limit <= 0) return null;
        List<ChatMessagePo> history = messageMapper.selectList(
                Wrappers.<ChatMessagePo>lambdaQuery()
                        .eq(ChatMessagePo::getSessionId, sessionId)
                        .eq(ChatMessagePo::getDeleted, 0)
                        .orderByDesc(ChatMessagePo::getCreatedAt)
                        .orderByDesc(ChatMessagePo::getId)
                        .last("LIMIT " + limit));
        if (history.isEmpty()) return null;
        Collections.reverse(history);
        List<ChatMessage> result = new ArrayList<>(history.size());
        for (ChatMessagePo po : history) {
            ChatMessage msg = new ChatMessage();
            msg.setRole(po.getRole());
            msg.setContent(po.getContent());
            result.add(msg);
        }
        return result;
    }

    // ========== 会话管理 ==========

    @Override
    public List<ChatSessionPo> listSessions(Long agentId) {
        return sessionMapper.selectList(
                Wrappers.<ChatSessionPo>lambdaQuery()
                        .eq(ChatSessionPo::getAgentId, agentId)
                        .orderByDesc(ChatSessionPo::getUpdatedAt));
    }

    @Override
    public ChatSessionPo getSession(Long sessionId) {
        ChatSessionPo session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "会话不存在");
        }
        return session;
    }

    @Override
    public List<ChatMessagePo> listMessages(Long sessionId) {
        return messageMapper.selectList(
                Wrappers.<ChatMessagePo>lambdaQuery()
                        .eq(ChatMessagePo::getSessionId, sessionId)
                        .eq(ChatMessagePo::getDeleted, 0)
                        .orderByAsc(ChatMessagePo::getCreatedAt)
                        .orderByAsc(ChatMessagePo::getId));
    }

    @Override
    public void deleteSession(Long sessionId) {
        ChatSessionPo session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "会话不存在");
        }
        // 级联逻辑删除关联消息
        messageMapper.update(null,
                Wrappers.<ChatMessagePo>lambdaUpdate()
                        .set(ChatMessagePo::getDeleted, 1)
                        .eq(ChatMessagePo::getSessionId, sessionId));
        sessionMapper.deleteById(sessionId);
    }

    // ========== 私有辅助方法 ==========

    private ProviderAdapter getAdapter(String providerType) {
        ProviderAdapter adapter = adapterMap.get(providerType.toUpperCase());
        if (adapter == null) {
            throw new BizException(ErrorCode.PROVIDER_CONFIG_ERROR,
                    "不支持的供应商类型: " + providerType);
        }
        return adapter;
    }

    private ChatRequest buildChatRequest(AgentDetailResponse agent, Long sessionId, String userContent) {
        List<ChatMessage> messages = new ArrayList<>();

        if (agent.getSystemPrompt() != null && !agent.getSystemPrompt().isBlank()) {
            ChatMessage sysMsg = new ChatMessage();
            sysMsg.setRole("system");
            sysMsg.setContent(agent.getSystemPrompt());
            messages.add(sysMsg);
        }

        int turns = agent.getMaxContextTurns() != null ? agent.getMaxContextTurns() : 20;
        int limit = turns * 2;
        if (limit > 0 && sessionId != null) {
            List<ChatMessagePo> history = messageMapper.selectList(
                    Wrappers.<ChatMessagePo>lambdaQuery()
                            .eq(ChatMessagePo::getSessionId, sessionId)
                            .eq(ChatMessagePo::getDeleted, 0)
                            .orderByDesc(ChatMessagePo::getCreatedAt)
                            .orderByDesc(ChatMessagePo::getId)
                            .last("LIMIT " + limit));
            Collections.reverse(history);
            for (ChatMessagePo po : history) {
                ChatMessage msg = new ChatMessage();
                msg.setRole(po.getRole());
                msg.setContent(po.getContent());
                messages.add(msg);
            }
        }

        ChatMessage userMsg = new ChatMessage();
        userMsg.setRole("user");
        userMsg.setContent(userContent);
        messages.add(userMsg);

        // ─── RAG 知识库检索 ───
        List<Long> kbIds = knowledgeService.getKnowledgeBaseIdsByAgent(agent.getId());
        log.info("[chat] RAG check: agentId={}, kbIds={}", agent.getId(), kbIds);
        if (!kbIds.isEmpty()) {
            try {
                float[] queryVec = embeddingClient.embed(
                        knowledgeProperties.getEmbedding().getBaseUrl(),
                        knowledgeProperties.getEmbedding().getApiKey(),
                        knowledgeProperties.getEmbedding().getModel(),
                        userContent);
                log.info("[chat] RAG embed done, agentId={}", agent.getId());

                List<VectorRepository.SimilarityResult> results;
                if (kbIds.size() == 1) {
                    results = vectorRepository.searchByKnowledgeBase(queryVec, kbIds.get(0), 3);
                } else {
                    results = vectorRepository.search(queryVec, 3);
                }
                log.info("[chat] RAG search done, agentId={}, rawResults={}", agent.getId(), results.size());
                if (!results.isEmpty()) {
                    log.info("[chat] RAG sample sim: {}", results.stream()
                            .map(r -> String.format("%.4f", r.getSimilarity()))
                            .collect(Collectors.joining(", ")));
                }

                List<VectorRepository.SimilarityResult> filtered = results.stream()
                        .filter(r -> r.getSimilarity() != null && r.getSimilarity() >= 0.65)
                        .collect(Collectors.toList());
                log.info("[chat] RAG filter done, agentId={}, afterFilter={}", agent.getId(), filtered.size());

                if (!filtered.isEmpty()) {
                    StringBuilder ragSb = new StringBuilder();
                    ragSb.append("\n\n请基于以下参考资料回答用户问题。\n");
                    ragSb.append("如果资料中没有相关信息，直接说\"我没有找到相关资料\"，不要编造。\n\n");
                    ragSb.append("【参考资料】\n");
                    for (int i = 0; i < filtered.size(); i++) {
                        ragSb.append("[").append(i + 1).append("] ")
                                .append(filtered.get(i).getContent()).append("\n");
                    }

                    String ragText = ragSb.toString();
                    boolean injected = false;
                    for (ChatMessage msg : messages) {
                        if ("system".equals(msg.getRole())) {
                            msg.setContent(msg.getContent() + ragText);
                            injected = true;
                            break;
                        }
                    }
                    if (!injected) {
                        ChatMessage sysMsg = new ChatMessage();
                        sysMsg.setRole("system");
                        sysMsg.setContent(ragText.trim());
                        messages.add(0, sysMsg);
                    }
                }
            } catch (Exception e) {
                log.warn("[chat] RAG retrieval failed (chat continues without context): {}", e.getMessage());
            }
        }

        ChatRequest request = new ChatRequest();
        request.setModel(agent.getModelName());
        request.setMessages(messages);
        if (agent.getTemperature() != null) {
            request.setTemperature(agent.getTemperature().doubleValue());
        }
        if (agent.getTopP() != null) {
            request.setTopP(agent.getTopP().doubleValue());
        }
        if (agent.getMaxTokens() != null) {
            request.setMaxTokens(agent.getMaxTokens());
        }
        return request;
    }

    /** 构建 tool definitions（给 LLM 的 function calling schema） */
    private List<Map<String, Object>> buildToolDefinitions() {
        return toolExecutors.stream().map(tool -> {
            Map<String, Object> function = new LinkedHashMap<>();
            function.put("name", tool.getName());
            function.put("description", tool.getDescription());

            Map<String, Object> parameters = tool.getParametersSchema();
            function.put("parameters", parameters);

            Map<String, Object> definition = new LinkedHashMap<>();
            definition.put("type", "function");
            definition.put("function", function);
            return definition;
        }).collect(Collectors.toList());
    }

    /** 执行工具调用 */
    private String executeTool(ToolCall toolCall) {
        for (ToolExecutor executor : toolExecutors) {
            if (executor.getName().equals(toolCall.getFunctionName())) {
                return executor.execute(toolCall.getArguments());
            }
        }
        return "未知工具: " + toolCall.getFunctionName();
    }

    private void sendMetaEvent(SseEmitter emitter, Long sessionId, Long messageId) {
        try {
            String meta = "{\"sessionId\":" + sessionId + ",\"messageId\":" + messageId + "}";
            emitter.send(SseEmitter.event().name("meta").data(meta));
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "SSE 连接建立失败");
        }
    }

    // ========== MCP 工具调用支持 ==========

    /**
     * 加载 Agent 绑定的 MCP 工具列表（从 agent_tool + t_mcp_tool 查）。
     */
    private List<McpToolVo> loadAgentMcpTools(AgentDetailResponse agent) {
        List<AgentDetailResponse.AgentTool> tools = agent.getTools();
        if (tools == null || tools.isEmpty()) return Collections.emptyList();
        List<Long> toolIds = tools.stream()
                .map(AgentDetailResponse.AgentTool::getToolId)
                .collect(Collectors.toList());
        return mcpServerService.listToolsByIds(toolIds);
    }

    /**
     * 从 MCP 工具构建 tool definitions（OpenAI function calling 格式）。
     */
    private List<Map<String, Object>> buildMcpToolDefinitions(List<McpToolVo> tools) {
        return tools.stream().map(tool -> {
            Map<String, Object> function = new LinkedHashMap<>();
            function.put("name", tool.getName());
            function.put("description", tool.getDescription() != null ? tool.getDescription() : "");

            Map<String, Object> parameters;
            if (tool.getInputSchema() != null && !tool.getInputSchema().isBlank()) {
                try {
                    parameters = objectMapper.readValue(tool.getInputSchema(), LinkedHashMap.class);
                } catch (Exception e) {
                    log.warn("[chat] failed to parse inputSchema for tool '{}', using empty schema", tool.getName());
                    parameters = defaultToolParameters();
                }
            } else {
                parameters = defaultToolParameters();
            }
            function.put("parameters", parameters);

            Map<String, Object> definition = new LinkedHashMap<>();
            definition.put("type", "function");
            definition.put("function", function);
            return definition;
        }).collect(Collectors.toList());
    }

    private static Map<String, Object> defaultToolParameters() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", "object");
        p.put("properties", new LinkedHashMap<>());
        return p;
    }

    /**
     * 处理 MCP 工具调用流程：第一次 LLM 调用（同步）→ 工具执行 → 第二次 LLM 调用（流式）。
     */
    private void handleMcpToolFlow(SseEmitter emitter, ChatRequest chatRequest,
                                    ProviderAdapter adapter, LlmProviderPo provider,
                                    Long sessionId, ChatMessagePo userMsg,
                                    long startTime, List<McpToolVo> boundTools) {
        // 构建 toolName → McpToolVo 映射，便于工具执行时查找 mcpServerId
        Map<String, McpToolVo> toolMap = boundTools.stream()
                .collect(Collectors.toMap(McpToolVo::getName, Function.identity()));
        log.info("[chat] MCP flow start: sessionId={}, tools={}",
                sessionId, toolMap.keySet());

        try {
            // ─── 第一次 LLM 调用（同步） ───
            ChatResponse firstResponse = adapter.chat(chatRequest, provider, standardClient);

            if ("tool_calls".equals(firstResponse.getFinishReason())
                    && firstResponse.getToolCalls() != null
                    && !firstResponse.getToolCalls().isEmpty()) {

                // 追加 assistant 消息（含 tool_calls）
                ChatMessage assistantMsg = new ChatMessage();
                assistantMsg.setRole("assistant");
                assistantMsg.setContent(firstResponse.getContent());
                assistantMsg.setToolCalls(firstResponse.getToolCalls());
                chatRequest.getMessages().add(assistantMsg);

                // 执行每个工具调用，结果作为 role=tool 消息追加
                for (ToolCall tc : firstResponse.getToolCalls()) {
                    log.info("[chat] executing MCP tool: sessionId={}, tool={}, args={}",
                            sessionId, tc.getFunctionName(), tc.getArguments());
                    String result = executeMcpTool(tc, toolMap);

                    ChatMessage toolMsg = new ChatMessage();
                    toolMsg.setRole("tool");
                    toolMsg.setToolCallId(tc.getId());
                    toolMsg.setContent(result);
                    chatRequest.getMessages().add(toolMsg);
                }

                // ─── 第二次 LLM 调用（同步获取 firstResponse，再流式输出） ───
                ChatResponse secondResponse = adapter.chat(chatRequest, provider, standardClient);
                if (secondResponse.getContent() != null && !secondResponse.getContent().isBlank()) {
                    streamFinalResponse(emitter, chatRequest, adapter, provider,
                            sessionId, userMsg, secondResponse, startTime);
                } else {
                    messageWriter.saveAssistantMessage(sessionId, secondResponse,
                            System.currentTimeMillis() - startTime);
                    emitter.send(SseEmitter.event().name("done").data(secondResponse));
                    emitter.complete();
                }
            } else {
                // 没有工具调用，直接流式输出
                if (firstResponse.getContent() != null && !firstResponse.getContent().isBlank()) {
                    streamFinalResponse(emitter, chatRequest, adapter, provider,
                            sessionId, userMsg, firstResponse, startTime);
                } else {
                    long elapsed = System.currentTimeMillis() - startTime;
                    messageWriter.saveAssistantMessage(sessionId, firstResponse, elapsed);
                    emitter.send(SseEmitter.event().name("done").data(firstResponse));
                    emitter.complete();
                }
            }
        } catch (Exception e) {
            log.error("[chat] MCP tool flow error, sessionId={}", sessionId, e);
            try {
                emitter.send(SseEmitter.event().name("error").data(
                        e.getMessage() != null ? e.getMessage() : "系统内部错误"));
                emitter.completeWithError(e);
            } catch (IOException ioe) { log.debug("SSE send failed, client may have disconnected", ioe); }
        }
    }

    /**
     * 通过 MCP 执行工具调用。失败时返回错误信息给 LLM，不抛异常。
     */
    private String executeMcpTool(ToolCall toolCall, Map<String, McpToolVo> toolMap) {
        McpToolVo toolVo = toolMap.get(toolCall.getFunctionName());
        if (toolVo == null) {
            log.warn("[chat] tool not found in bound tools: {}", toolCall.getFunctionName());
            return "错误：未找到工具「" + toolCall.getFunctionName() + "」";
        }
        long t = System.currentTimeMillis();
        try {
            Map<String, Object> args;
            if (toolCall.getArguments() != null && !toolCall.getArguments().isBlank()) {
                args = objectMapper.readValue(toolCall.getArguments(), LinkedHashMap.class);
            } else {
                args = Collections.emptyMap();
            }
            String result = mcpClientService.callTool(toolVo.getMcpServerId(),
                    toolCall.getFunctionName(), args);
            long elapsed = System.currentTimeMillis() - t;
            String preview = result.length() > 120 ? result.substring(0, 120) + "…" : result;
            log.info("[chat] MCP tool result: tool={}, elapsed={}ms, result={}",
                    toolCall.getFunctionName(), elapsed, preview);
            return result;
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - t;
            log.warn("[chat] MCP tool failed: tool={}, elapsed={}ms, error={}",
                    toolCall.getFunctionName(), elapsed, e.getMessage());
            return "工具调用失败: " + e.getMessage();
        }
    }
}
