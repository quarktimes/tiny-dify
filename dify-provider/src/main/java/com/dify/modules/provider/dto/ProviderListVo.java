package com.dify.modules.provider.dto;

import com.dify.modules.provider.entity.ProviderType;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ProviderListVo {

    private Long id;
    private String name;
    private ProviderType providerType;
    private String baseUrl;
    private Boolean enabled;
    private Integer sortOrder;
    private LocalDateTime createdAt;

    private String healthStatus;
    private Integer latencyMs;
    private Integer failCount;
    private String errorMessage;
    private Integer modelCount;
}
