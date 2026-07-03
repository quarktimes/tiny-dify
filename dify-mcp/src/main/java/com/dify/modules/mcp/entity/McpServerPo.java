package com.dify.modules.mcp.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.dify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("t_mcp_server")
public class McpServerPo extends BaseEntity {
    private String name;
    private String description;
    private String protocol;
    private String url;
    private String config;
    @TableField("is_enabled")
    private Boolean enabled;
}
