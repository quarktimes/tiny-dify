package com.dify.modules.knowledge.dto;

import lombok.Data;

@Data
public class UpdateKnowledgeBaseRequest {
    private String name;
    private String description;
    private Boolean enabled;
}
