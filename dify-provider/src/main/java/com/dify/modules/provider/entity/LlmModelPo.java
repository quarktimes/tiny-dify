package com.dify.modules.provider.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.dify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * LLM 模型 PO。
 */
@Getter
@Setter
@TableName(value = "t_llm_model", autoResultMap = true)
public class LlmModelPo extends BaseEntity {

    private Long providerId;

    private String modelCode;

    private String displayName;

    private String modelType = "CHAT";

    private Integer contextWindow;

    private Integer maxOutput;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<ModelCapability> capabilities;

    private Boolean enabled = true;

    private Integer sortOrder;
}
