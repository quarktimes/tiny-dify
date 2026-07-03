package com.dify.modules.provider.service.adapter;

import com.dify.modules.provider.service.adapter.dto.ChatResponse;
import com.dify.modules.provider.service.adapter.dto.ToolCall;

/**
 * 流式 Chat 回调。
 * 各 adapter 在收到 LLM 的 SSE 数据时回调相应方法，
 * 调用方（ChatService）实时推送给前端。
 */
public interface StreamCallback {

    /** 收到一个文本 delta 片段 */
    void onToken(String token);

    /** 收到一个完整的 tool_call */
    void onToolCall(ToolCall toolCall);

    /** 流正常结束 */
    void onComplete(ChatResponse response);

    /** 流异常结束 */
    void onError(Throwable error);
}
