package com.dify.modules.workflow.dto;

import lombok.Data;

import java.util.Map;

/**
 * 节点传输对象。
 * <p>
 * 创建时 nodeKey 是客户端的标识键，边通过 nodeKey 引用节点。
 */
@Data
public class WorkflowNodeDto {
    /** 创建时客户端的节点标识键（边通过它引用节点） */
    private String nodeKey;

    /** 数据库 ID，查询时填充 */
    private Long id;

    private String name;
    private String type;
    private Map<String, Object> config;
    private Integer sortOrder;
}
