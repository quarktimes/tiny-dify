package com.dify.modules.workflow.dto;

import lombok.Data;

import java.util.List;

/**
 * 创建/更新工作流的请求体。
 * <p>
 * 包含完整的节点和边列表。更新时会替换全部已有数据。
 */
@Data
public class WorkflowSaveRequest {
    private String name;
    private String description;
    private String status;

    /** 节点列表，有序 */
    private List<WorkflowNodeDto> nodes;

    /** 边列表，有序 */
    private List<WorkflowEdgeDto> edges;
}
