package com.dify.modules.provider.service.adapter.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * 单条对话消息。
 * 兼容 OpenAI / Claude / Ollama 等主流格式的通用结构。
 */
@Data
public class ChatMessage {
    /** system / user / assistant / tool */
    private String role;

    /** 文本内容（assistant 纯 tool_call 时可为 null） */
    private String content;

    /** assistant 的 tool_call 列表 */
    @JsonProperty("tool_calls")
    private List<ToolCall> toolCalls;

    /** tool 角色关联的 tool_call_id */
    @JsonProperty("tool_call_id")
    private String toolCallId;

    /** DeepSeek reasoning content（思考模式必传） */
    @JsonProperty("reasoning_content")
    private String reasoningContent = "";
}
