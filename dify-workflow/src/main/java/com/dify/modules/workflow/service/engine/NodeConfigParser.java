package com.dify.modules.workflow.service.engine;

import com.dify.modules.workflow.service.NodeConfig;
import com.dify.modules.workflow.service.engine.executor.NodeConfigDef;
import com.dify.modules.workflow.service.engine.executor.NodeConfigDef.ApiCallConfig;
import com.dify.modules.workflow.service.engine.executor.NodeConfigDef.ConditionNodeConfig;
import com.dify.modules.workflow.service.engine.executor.NodeConfigDef.KnowledgeConfig;
import com.dify.modules.workflow.service.engine.executor.NodeConfigDef.LlmNodeConfig;
import org.springframework.stereotype.Component;

/**
 * 节点配置解析器。
 * <p>
 * 将持久化的 NodeConfig（Jackson 序列化格式）转换为执行器所需的 NodeConfigDef（typed record）。
 */
@Component
public class NodeConfigParser {

    /**
     * 根据节点类型和持久化配置，解析为执行器所需的 typed config。
     *
     * @param nodeType 节点类型（小写，如 "llm"、"condition"）
     * @param config   持久化的 NodeConfig
     * @return NodeConfigDef，START 和 END 节点返回 null
     */
    public NodeConfigDef parse(String nodeType, NodeConfig config) {
        if (config == null) return null;

        return switch (nodeType.toLowerCase()) {
            case "llm" -> parseLlm((NodeConfig.LLM) config);
            case "condition" -> parseCondition((NodeConfig.Condition) config);
            case "api_call" -> parseApiCall((NodeConfig.ApiCall) config);
            case "knowledge_retrieval" -> parseKnowledge((NodeConfig.KnowledgeRetrieval) config);
            default -> null; // start, end 没有 executor 配置
        };
    }

    private LlmNodeConfig parseLlm(NodeConfig.LLM llm) {
        return new LlmNodeConfig(llm.model(), llm.prompt(), llm.outputVariable(),
                Boolean.TRUE.equals(llm.skipHistory()));
    }

    private ConditionNodeConfig parseCondition(NodeConfig.Condition cond) {
        String expr = "{{" + cond.variable() + "}}";
        return new ConditionNodeConfig(expr, "_condition_result");
    }

    private ApiCallConfig parseApiCall(NodeConfig.ApiCall api) {
        return new ApiCallConfig(api.url(), api.method(), api.headers(), api.body(), api.outputVariable());
    }

    private KnowledgeConfig parseKnowledge(NodeConfig.KnowledgeRetrieval kr) {
        return new KnowledgeConfig(kr.kbIds(), kr.query(), kr.topK(), kr.threshold(), kr.outputVariable());
    }
}
