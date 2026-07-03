package com.dify.modules.workflow.dto;

import lombok.Data;

/**
 * 边传输对象。
 * <p>
 * 创建时 sourceNodeKey / targetNodeKey 引用节点的 nodeKey，
 * 服务端将其映射为真实的 sourceNodeId / targetNodeId。
 */
@Data
public class WorkflowEdgeDto {
    /** 创建时引用源节点的 nodeKey */
    private String sourceNodeKey;

    /** 创建时引用目标节点的 nodeKey */
    private String targetNodeKey;

    /** 数据库 ID，查询时填充 */
    private Long id;

    private Long sourceNodeId;
    private Long targetNodeId;

    /** 条件分支标签（对应条件节点的出边，普通节点为 null） */
    private String condition;

    private Integer sortOrder;
}
