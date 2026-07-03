package com.dify.modules.provider.service.adapter.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * LLM 返回的 tool_call。
 * 与 OpenAI / Claude function calling 格式对齐。
 */
@Data
public class ToolCall {
    /** 调用 ID，如 "call_abc123" */
    private String id;

    /** 类型，固定 "function" */
    private String type = "function";

    /** 内部存储的函数名，序列化为 function.name */
    @JsonIgnore
    private String functionName;

    /** 内部存储的参数字符串（JSON），序列化为 function.arguments */
    @JsonIgnore
    private String arguments;

    /**
     * 序列化为 "function": {"name": "...", "arguments": "..."}
     */
    @JsonProperty("function")
    public Map<String, String> getFunction() {
        if (functionName == null && arguments == null) return null;
        Map<String, String> fn = new LinkedHashMap<>();
        if (functionName != null) fn.put("name", functionName);
        if (arguments != null) fn.put("arguments", arguments);
        return fn;
    }

    /**
     * 反序列化时从 "function": {"name": "...", "arguments": "..."} 读取
     */
    @JsonProperty("function")
    public void setFunction(Map<String, Object> fn) {
        if (fn == null) return;
        if (fn.get("name") instanceof String) {
            this.functionName = (String) fn.get("name");
        }
        if (fn.get("arguments") instanceof String) {
            this.arguments = (String) fn.get("arguments");
        }
    }
}
