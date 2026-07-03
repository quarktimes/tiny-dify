package com.dify.modules.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("t_mcp_tool")
public class McpToolPo extends BaseEntity {
    private Long mcpServerId;
    private String name;
    private String description;
    private String inputSchema;
}
