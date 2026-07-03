package com.dify.modules.workflow.service.engine.executor;

import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 节点执行器注册中心。
 * <p>
 * Spring 自动注入所有 NodeExecutor 实现，按 nodeType() 建立索引。
 * WorkflowEngine 通过 get(type) 获取对应执行器。
 */
@Slf4j
@Component
public class NodeExecutorRegistry {

    private final Map<String, NodeExecutor> executorMap;

    public NodeExecutorRegistry(List<NodeExecutor> executors) {
        this.executorMap = new HashMap<>();
        for (NodeExecutor ex : executors) {
            String type = ex.nodeType().toUpperCase();
            if (executorMap.containsKey(type)) {
                log.warn("[workflow] duplicate executor type: {}", type);
            }
            executorMap.put(type, ex);
        }
        log.info("[workflow] executor registry initialized: {}", executorMap.keySet());
    }

    /**
     * 按节点类型获取执行器。
     *
     * @param nodeType 节点类型（全大写），如 "LLM"、"CONDITION"
     * @return NodeExecutor
     * @throws BizException 未知节点类型时抛出
     */
    public NodeExecutor get(String nodeType) {
        NodeExecutor executor = executorMap.get(nodeType.toUpperCase());
        if (executor == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不支持的节点类型: " + nodeType);
        }
        return executor;
    }

    /**
     * 返回所有注册的类型。
     */
    public Map<String, NodeExecutor> getAll() {
        return new HashMap<>(executorMap);
    }
}
