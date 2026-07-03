package com.dify.modules.workflow.service.engine.executor;

import com.dify.modules.knowledge.service.KnowledgeService;
import com.dify.modules.workflow.service.engine.executor.NodeConfigDef.KnowledgeConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 知识库检索节点执行器。
 * <p>
 * 解析 KnowledgeConfig（kbIds、query、topK），
 * 调 KnowledgeService 执行向量检索，结果拼成上下文文本写入变量。
 */
@Slf4j
@Component
public class KnowledgeNodeExecutor implements NodeExecutor {

    private static final double DEFAULT_THRESHOLD = 0.65;

    private final KnowledgeService knowledgeService;

    public KnowledgeNodeExecutor(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @Override
    public String nodeType() {
        return "KNOWLEDGE";
    }

    @Override
    public void execute(WorkflowNode node, NodeConfigDef config, ExecutionContext ctx) throws Exception {
        KnowledgeConfig kbConfig = (KnowledgeConfig) config;

        if (kbConfig.kbIds() == null || kbConfig.kbIds().isEmpty()) {
            log.warn("[workflow] knowledge node '{}' has no kbIds, skipping", node.getName());
            ctx.set(node.getNodeKey(), kbConfig.outputVariable(), "");
            return;
        }

        // 1. 解析查询模板
        String query = ctx.resolve(kbConfig.query());
        int topK = kbConfig.topK() != null ? kbConfig.topK() : 3;
        double threshold = kbConfig.threshold() != null ? kbConfig.threshold() : DEFAULT_THRESHOLD;

        // 2. 检索知识库
        long startTime = System.currentTimeMillis();
        String context = knowledgeService.searchChunks(kbConfig.kbIds(), query, topK, threshold);
        long elapsed = System.currentTimeMillis() - startTime;

        // 3. 写入上下文
        ctx.set(node.getNodeKey(), kbConfig.outputVariable(), context);

        log.info("[workflow] knowledge node '{}' done, kbIds={}, query='{}', elapsed={}ms, resultLen={}",
                node.getName(), kbConfig.kbIds(), query, elapsed, context.length());
    }
}
