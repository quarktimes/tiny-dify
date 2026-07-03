package com.dify.modules.chat.controller.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateSessionRequest {

    @NotNull(message = "agentId 不能为空")
    private Long agentId;
}
