package com.dify.modules.agent.dto;

import lombok.Data;

@Data
public class AgentListQuery {

    private String keyword;

    private Boolean enabled;

    private int page = 1;

    private int size = 10;
}
