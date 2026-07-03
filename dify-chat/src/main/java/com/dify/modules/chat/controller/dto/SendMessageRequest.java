package com.dify.modules.chat.controller.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SendMessageRequest {

    /** 会话 ID，null 时创建新会话（需提供 agentId） */
    private Long sessionId;

    /** Agent ID，sessionId 为 null 时必填 */
    private Long agentId;

    /** 用户消息内容 */
    @NotBlank(message = "消息内容不能为空")
    private String content;
}
