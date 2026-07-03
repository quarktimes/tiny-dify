package com.dify.modules.chat.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 对话消息 —— t_chat_message
 */
@Getter
@Setter
@TableName("t_chat_message")
public class ChatMessagePo extends BaseEntity {

    private Long sessionId;

    private String role;

    private String content;

    private Integer tokens;

    private String modelName;

    private Integer latencyMs;

    /** 0-正常 1-中断 */
    private Integer status;
}
