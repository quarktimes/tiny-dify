package com.dify.modules.provider.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.dify.common.entity.BaseEntity;
import com.dify.modules.provider.handler.EncryptedMapTypeHandler;
import lombok.Getter;
import lombok.Setter;

import java.util.Map;

/**
 * LLM 供应商配置 PO。
 */
@Getter
@Setter
@TableName(value = "t_llm_provider", autoResultMap = true)
public class LlmProviderPo extends BaseEntity {

    private String name;

    private ProviderType providerType;

    private String baseUrl;

    @TableField(typeHandler = EncryptedMapTypeHandler.class)
    private Map<String, String> authConfig;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, String> extraConfig;

    private Integer sortOrder;

    private Boolean enabled = true;
}
