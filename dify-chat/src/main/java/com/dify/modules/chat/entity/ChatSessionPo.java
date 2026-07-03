package com.dify.modules.chat.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 对话会话 —— t_chat_session
 */
@Getter
@Setter
@TableName("t_chat_session")
public class ChatSessionPo extends BaseEntity {

    private String title;

    private Long agentId;

    private String summary;

    private Integer status;
}
