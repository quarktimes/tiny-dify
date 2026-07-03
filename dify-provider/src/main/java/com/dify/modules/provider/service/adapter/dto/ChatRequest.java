package com.dify.modules.provider.service.adapter.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * LLM Chat 调用请求。
 * 适配器将此对象序列化为各供应商特定的请求体格式。
 */
@Data
public class ChatRequest {

    /** 模型名，如 "gpt-4"、"claude-sonnet-4" */
    private String model;

    /** 消息列表（含 system prompt、历史、当前消息） */
    private List<ChatMessage> messages;

    /** 温度参数，范围 0-2 */
    private Double temperature;

    /** 核采样参数，范围 0-1 */
    @JsonProperty("top_p")
    private Double topP;

    /** 最大输出 token 数 */
    @JsonProperty("max_tokens")
    private Integer maxTokens;

    /** 供应商特定参数（如 Anthropic 的 max_tokens 放在顶层） */
    private Map<String, Object> extraParams;

    /** 是否流式输出（streamChat 时自动设置为 true，序列化为 "stream": true） */
    private Boolean stream;

    /** 工具定义列表（function calling） */
    private List<Map<String, Object>> tools;
}
