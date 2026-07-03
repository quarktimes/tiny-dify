package com.dify.modules.agent.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AgentListVo {

    private Long id;
    private String name;
    private String description;
    private Long providerId;
    private String providerName;
    private String modelName;
    private Boolean enabled;
    private Integer toolCount;
    private LocalDateTime createdAt;
}
