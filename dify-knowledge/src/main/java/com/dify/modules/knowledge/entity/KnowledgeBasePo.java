package com.dify.modules.knowledge.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.dify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("t_knowledge_base")
public class KnowledgeBasePo extends BaseEntity {
    private String name;
    private String description;
    private Boolean enabled;

    /** 文档数量（非数据库字段，列表查询时动态填充） */
    @TableField(exist = false)
    private Integer documentCount;
}
