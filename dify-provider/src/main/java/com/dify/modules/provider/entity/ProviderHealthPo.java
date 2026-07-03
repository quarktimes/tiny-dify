package com.dify.modules.provider.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 供应商健康状态 PO。
 * 高频写入，独立表避免影响 t_llm_provider 的缓存。
 */
@Getter
@Setter
@TableName("t_provider_health")
public class ProviderHealthPo {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long providerId;

    private HealthStatus status = HealthStatus.UNKNOWN;

    private LocalDateTime lastCheckAt;

    private LocalDateTime lastSuccessAt;

    private Integer failCount = 0;

    private Integer latencyMs;

    private String errorMessage;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
