package com.dify.modules.chat.service;

import java.util.Map;

/**
 * LLM 工具执行器接口。
 * 每个工具提供一个 function schema 描述（给 LLM 识别）和执行方法。
 */
public interface ToolExecutor {

    /** 工具名，如 "stock_query" */
    String getName();

    /** 工具描述，供 LLM 选择工具时用 */
    String getDescription();

    /** function calling 的 JSON Schema 定义（parameters 部分） */
    Map<String, Object> getParametersSchema();

    /**
     * 执行工具调用。
     *
     * @param arguments JSON 格式的参数（由 LLM 生成）
     * @return 工具执行结果文本
     */
    String execute(String arguments);
}
