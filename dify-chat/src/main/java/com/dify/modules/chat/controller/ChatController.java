package com.dify.modules.chat.controller;

import com.dify.common.web.Result;
import com.dify.modules.chat.service.ChatService;
import com.dify.modules.chat.entity.ChatMessagePo;
import com.dify.modules.chat.entity.ChatSessionPo;
import com.dify.modules.chat.controller.dto.CreateSessionRequest;
import com.dify.modules.chat.controller.dto.SendMessageRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/sessions")
    public Result<ChatSessionPo> createSession(@Valid @RequestBody CreateSessionRequest request) {
        ChatSessionPo session = chatService.createSession(request.getAgentId());
        return Result.ok(session);
    }

    @GetMapping("/sessions")
    public Result<List<ChatSessionPo>> listSessions(@RequestParam Long agentId) {
        return Result.ok(chatService.listSessions(agentId));
    }

    @GetMapping("/sessions/{id}")
    public Result<ChatSessionPo> getSession(@PathVariable Long id) {
        return Result.ok(chatService.getSession(id));
    }

    @GetMapping("/sessions/{id}/messages")
    public Result<List<ChatMessagePo>> listMessages(@PathVariable Long id) {
        return Result.ok(chatService.listMessages(id));
    }

    @DeleteMapping("/sessions/{id}")
    public Result<Void> deleteSession(@PathVariable Long id) {
        chatService.deleteSession(id);
        return Result.ok();
    }

    @PostMapping(value = "/send-message", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter sendMessage(@Valid @RequestBody SendMessageRequest request) {
        return chatService.sendMessage(
                request.getSessionId(),
                request.getAgentId(),
                request.getContent());
    }
}
