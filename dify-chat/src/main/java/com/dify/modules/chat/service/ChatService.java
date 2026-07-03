package com.dify.modules.chat.service;

import com.dify.modules.chat.entity.ChatMessagePo;
import com.dify.modules.chat.entity.ChatSessionPo;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 对话引擎服务接口。
 * <p>
 * 跨模块调用入口，其他模块（如 workflow）通过此接口发送消息。
 */
public interface ChatService {

    /**
     * 创建新会话。
     *
     * @param agentId 关联的 Agent ID
     * @return 新创建的会话 PO
     */
    ChatSessionPo createSession(Long agentId);

    /**
     * 发送消息并返回 SSE 流。
     *
     * @param sessionId 会话 ID，null 时创建新会话（需提供 agentId）
     * @param agentId    Agent ID，sessionId 为 null 时必填
     * @param content    用户消息内容
     * @return SSE 事件流，按序推送：meta → (token | tool_call)* → done | error
     */
    SseEmitter sendMessage(Long sessionId, Long agentId, String content);

    /**
     * 查询 Agent 下的会话列表，按最后活动时间倒序。
     */
    List<ChatSessionPo> listSessions(Long agentId);

    /**
     * 查询会话详情。
     */
    ChatSessionPo getSession(Long sessionId);

    /**
     * 查询会话的消息列表，按时间正序。
     */
    List<ChatMessagePo> listMessages(Long sessionId);

    /**
     * 逻辑删除会话。
     */
    void deleteSession(Long sessionId);
}
