package com.dify.modules.workflow.service.engine.executor;

import java.util.Map;

/**
 * 工作流执行时的节点域对象。
 * <p>
 * 携带节点的标识信息和原始配置，由 WorkflowEngine 在加载工作流时构建。
 */
public class WorkflowNode {

    private final String nodeKey;
    private final Long id;
    private final String name;
    private final String type;
    private final Map<String, Object> config;

    public WorkflowNode(String nodeKey, Long id, String name, String type, Map<String, Object> config) {
        this.nodeKey = nodeKey;
        this.id = id;
        this.name = name;
        this.type = type;
        this.config = config;
    }

    public String getNodeKey() {
        return nodeKey;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public Map<String, Object> getConfig() {
        return config;
    }
}
