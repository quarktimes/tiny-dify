package com.dify.modules.chat.service;

import com.dify.modules.chat.entity.ChatMessagePo;
import com.dify.modules.chat.mapper.ChatMessageMapper;
import com.dify.modules.provider.service.adapter.dto.ChatResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 消息持久化处理器。
 * <p>
 * 独立为单独的 Bean 以确保 {@code @Transactional} 通过 AOP 代理生效，
 * 避免在返回 SseEmitter 的方法上直接加事务注解。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatMessageWriter {

    private final ChatMessageMapper messageMapper;

    @Transactional(rollbackFor = Exception.class)
    public ChatMessagePo saveUserMessage(Long sessionId, String content) {
        ChatMessagePo msg = new ChatMessagePo();
        msg.setSessionId(sessionId);
        msg.setRole("user");
        msg.setContent(content);
        msg.setTokens(0);
        msg.setStatus(0);
        messageMapper.insert(msg);
        return msg;
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveAssistantMessage(Long sessionId, ChatResponse response, long elapsedMs) {
        ChatMessagePo msg = new ChatMessagePo();
        msg.setSessionId(sessionId);
        msg.setRole("assistant");
        msg.setContent(response.getContent() != null ? response.getContent() : "");
        msg.setModelName(response.getModel());
        msg.setLatencyMs((int) elapsedMs);
        msg.setStatus(0);
        if (response.getUsage() != null) {
            msg.setTokens(response.getUsage().totalTokens());
        }
        messageMapper.insert(msg);
    }

    @Transactional(rollbackFor = Exception.class)
    public void markMessageInterrupted(Long messageId) {
        ChatMessagePo msg = messageMapper.selectById(messageId);
        if (msg != null) {
            msg.setStatus(1);
            messageMapper.updateById(msg);
        }
    }
}
