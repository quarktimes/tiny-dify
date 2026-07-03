package com.dify.modules.provider.service.adapter.dto;

import lombok.Data;

import java.util.List;

/**
 * LLM Chat 调用响应。
 * 适配器将各供应商的响应反序列化为统一格式。
 */
@Data
public class ChatResponse {

    /** 回复文本（无 tool_call 时） */
    private String content;

    /** tool_call 列表（LLM 请求调用工具时） */
    private List<ToolCall> toolCalls;

    /** token 用量统计 */
    private TokenUsage usage;

    /** 结束原因：stop / length / tool_calls / error */
    private String finishReason;

    /** 实际响应的模型名 */
    private String model;
}
