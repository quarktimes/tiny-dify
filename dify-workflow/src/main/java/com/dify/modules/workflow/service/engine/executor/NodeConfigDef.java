package com.dify.modules.workflow.service.engine.executor;

import java.util.List;
import java.util.Map;

/**
 * 节点配置密封接口。
 * <p>
 * 每种节点类型有自己独立的 typed record。
 * 外层 WorkflowEngine 在加载工作流时将 Map 配置解析为对应的 record。
 */
public sealed interface NodeConfigDef {

    /** LLM 调用节点配置。 */
    record LlmNodeConfig(
            String model,
            String prompt,
            String outputVariable,
            boolean skipHistory
    ) implements NodeConfigDef {}

    /** 条件分支节点配置。 */
    record ConditionNodeConfig(
            String expression,
            String outputVariable
    ) implements NodeConfigDef {}

    /** API 调用节点配置。 */
    record ApiCallConfig(
            String url,
            String method,
            Map<String, String> headers,
            String body,
            String outputVariable
    ) implements NodeConfigDef {}

    /** 知识库检索节点配置。 */
    record KnowledgeConfig(
            List<Long> kbIds,
            String query,
            Integer topK,
            Double threshold,
            String outputVariable
    ) implements NodeConfigDef {}
}
