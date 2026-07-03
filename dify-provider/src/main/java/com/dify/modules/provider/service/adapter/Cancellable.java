package com.dify.modules.provider.service.adapter;

/**
 * 可取消的异步操作。
 * <p>
 * streamChat 返回此接口，调用方可在客户端断开或超时时取消正在进行的 LLM 调用。
 */
@FunctionalInterface
public interface Cancellable {

    /** 取消正在进行的 LLM 调用，释放 HTTP 连接 */
    void cancel();
}
