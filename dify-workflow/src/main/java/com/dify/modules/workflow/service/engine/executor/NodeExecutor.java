package com.dify.modules.workflow.service.engine.executor;

/**
 * 工作流节点执行器接口。
 * <p>
 * 每种节点类型实现一个 Executor，通过 nodeType() 注册到 NodeExecutorRegistry。
 * execute() 接收节点的元信息 + 类型化配置 + 上下文，执行后通过上下文传递变量。
 * 所有 Executor 内部 catch 异常，由外层 WorkflowEngine 统一处理。
 */
public interface NodeExecutor {

    /**
     * 返回此执行器支持的节点类型（全大写），如 "LLM"、"CONDITION"、"API_CALL"、"KNOWLEDGE"。
     */
    String nodeType();

    /**
     * 执行节点。
     *
     * @param node     节点元信息（nodeKey、id、name、type）
     * @param config   类型化配置（如 LlmNodeConfig、ConditionNodeConfig）
     * @param ctx      执行上下文，用于读写变量
     * @throws Exception 执行失败时抛出异常，由 WorkflowEngine 统一处理
     */
    void execute(WorkflowNode node, NodeConfigDef config, ExecutionContext ctx) throws Exception;
}
