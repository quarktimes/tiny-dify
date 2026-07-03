package com.dify.modules.workflow.service;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.util.List;
import java.util.Map;

/**
 * 工作流节点配置。每种节点类型有自己独立的配置结构。
 * <p>
 * JSON 序列化示例：
 * <pre>
 * { "type": "llm", "prompt": "...", "outputVariable": "reply", ... }
 * { "type": "condition", "variable": "intent", "cases": {...}, ... }
 * </pre>
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = NodeConfig.Start.class, name = "start"),
        @JsonSubTypes.Type(value = NodeConfig.End.class, name = "end"),
        @JsonSubTypes.Type(value = NodeConfig.LLM.class, name = "llm"),
        @JsonSubTypes.Type(value = NodeConfig.ApiCall.class, name = "api_call"),
        @JsonSubTypes.Type(value = NodeConfig.Condition.class, name = "condition"),
        @JsonSubTypes.Type(value = NodeConfig.KnowledgeRetrieval.class, name = "knowledge_retrieval"),
})
public sealed interface NodeConfig {

    /** 开始节点 */
    record Start() implements NodeConfig {}

    /** 结束节点 */
    record End(String outputVariable) implements NodeConfig {}

    /** LLM 调用节点 */
    record LLM(
            String prompt,
            String outputVariable,
            String model,
            Double temperature,
            Boolean skipHistory
    ) implements NodeConfig {}

    /** API 调用节点 */
    record ApiCall(
            String url,
            String method,
            Map<String, String> headers,
            String body,
            String outputVariable
    ) implements NodeConfig {}

    /** 条件分支节点 */
    record Condition(
            String variable,
            Map<String, String> cases
    ) implements NodeConfig {}

    /** 知识库检索节点 */
    record KnowledgeRetrieval(
            List<Long> kbIds,
            Integer topK,
            Double threshold,
            String query,
            String outputVariable
    ) implements NodeConfig {}
}
