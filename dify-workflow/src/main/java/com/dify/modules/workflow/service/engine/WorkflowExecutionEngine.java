package com.dify.modules.workflow.service.engine;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import com.dify.modules.provider.service.adapter.dto.ChatMessage;
import com.dify.modules.provider.service.adapter.dto.ToolCall;
import com.dify.modules.workflow.service.NodeConfig;
import com.dify.modules.workflow.service.engine.executor.ExecutionContext;
import com.dify.modules.workflow.service.engine.executor.NodeConfigDef;
import com.dify.modules.workflow.service.engine.executor.NodeExecutor;
import com.dify.modules.workflow.service.engine.executor.NodeExecutorRegistry;
import com.dify.modules.workflow.service.engine.executor.WorkflowNode;
import com.dify.modules.workflow.entity.WorkflowEdgePo;
import com.dify.modules.workflow.entity.WorkflowNodePo;
import com.dify.modules.workflow.entity.WorkflowNodeRunPo;
import com.dify.modules.workflow.entity.WorkflowPo;
import com.dify.modules.workflow.entity.WorkflowRunPo;
import com.dify.modules.workflow.mapper.WorkflowEdgeMapper;
import com.dify.modules.workflow.mapper.WorkflowNodeMapper;
import com.dify.modules.workflow.mapper.WorkflowNodeRunMapper;
import com.dify.modules.workflow.mapper.WorkflowRunMapper;
import com.dify.modules.workflow.mapper.WorkflowMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 工作流执行引擎。
 * <p>
 * 同步执行：execute(workflowId, userMessage) 阻塞直到工作流执行完毕。
 * CONDITION 节点按 ctx._condition_result 匹配边的 sourceLabel（"true"/"false"）。
 * 非条件节点优先走无条件边（sourceLabel IS NULL），无匹配时取第一条边。
 */
@Slf4j
@Component
public class WorkflowExecutionEngine {

    private static final int MAX_STEPS = 50;

    private final WorkflowMapper workflowMapper;
    private final WorkflowNodeMapper nodeMapper;
    private final WorkflowEdgeMapper edgeMapper;
    private final WorkflowRunMapper runMapper;
    private final WorkflowNodeRunMapper nodeRunMapper;
    private final NodeExecutorRegistry executorRegistry;
    private final NodeConfigParser configParser;
    private final ObjectMapper objectMapper;

    public WorkflowExecutionEngine(WorkflowMapper workflowMapper,
                          WorkflowNodeMapper nodeMapper,
                          WorkflowEdgeMapper edgeMapper,
                          WorkflowRunMapper runMapper,
                          WorkflowNodeRunMapper nodeRunMapper,
                          NodeExecutorRegistry executorRegistry,
                          NodeConfigParser configParser,
                          ObjectMapper objectMapper) {
        this.workflowMapper = workflowMapper;
        this.nodeMapper = nodeMapper;
        this.edgeMapper = edgeMapper;
        this.runMapper = runMapper;
        this.nodeRunMapper = nodeRunMapper;
        this.executorRegistry = executorRegistry;
        this.configParser = configParser;
        this.objectMapper = objectMapper;
    }

    /**
     * 执行工作流。同步阻塞直到完成或失败。
     *
     * @param workflowId  工作流 ID
     * @param userMessage 用户输入
     * @return 最终输出（END 节点 outputVariable 对应的 ctx 值）
     */
    public String execute(Long workflowId, String userMessage) {
        return execute(workflowId, userMessage, null, null, null);
    }

    /**
     * 执行工作流（带 MCP 工具 + 对话历史）。同步阻塞直到完成或失败。
     *
     * @param workflowId    工作流 ID
     * @param userMessage   用户输入
     * @param tools         MCP tool definitions（OpenAI function calling 格式），可为 null
     * @param toolExecutor  工具执行回调，接收 ToolCall 返回执行结果字符串，可为 null
     * @param chatHistory   对话历史（ChatMessage 列表），可为 null
     * @return 最终输出（END 节点 outputVariable 对应的 ctx 值）
     */
    public String execute(Long workflowId, String userMessage,
                           List<Map<String, Object>> tools,
                           Function<ToolCall, String> toolExecutor,
                           List<ChatMessage> chatHistory) {
        long startTime = System.currentTimeMillis();

        // ─── 1. 加载工作流 ───
        WorkflowPo workflow = workflowMapper.selectById(workflowId);
        if (workflow == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "工作流不存在: " + workflowId);
        }

        List<WorkflowNodePo> nodes = nodeMapper.selectByWorkflowId(workflowId);
        List<WorkflowEdgePo> edges = edgeMapper.selectList(
                Wrappers.<WorkflowEdgePo>lambdaQuery()
                        .eq(WorkflowEdgePo::getWorkflowId, workflowId)
                        .eq(WorkflowEdgePo::getDeleted, 0));

        if (nodes == null || nodes.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "工作流没有节点");
        }

        // ─── 2. 创建 WorkflowRun 记录 ───
        WorkflowRunPo run = createRun(workflowId, userMessage);

        // ─── 3. 构建索引 ───
        Map<Long, WorkflowNodePo> nodeMap = nodes.stream()
                .collect(Collectors.toMap(WorkflowNodePo::getId, Function.identity()));
        Map<Long, List<WorkflowEdgePo>> edgeMap = edges.stream()
                .collect(Collectors.groupingBy(WorkflowEdgePo::getSourceNodeId));

        // ─── 4. 找 START 节点 ───
        WorkflowNodePo start = findStart(nodes);

        // ─── 5. 准备上下文 ───
        ExecutionContext ctx = new ExecutionContext(userMessage);
        ctx.setTools(tools);
        ctx.setToolExecutor(toolExecutor);
        ctx.setChatHistory(chatHistory);

        // ─── 6. 执行循环 ───
        WorkflowNodePo current = start;
        String finalOutput = null;
        int stepCount = 0;

        try {
            while (current != null && stepCount < MAX_STEPS) {
                stepCount++;
                long nodeStartTime = System.currentTimeMillis();

                // START 节点 → 跳过，不创建执行记录
                if ("start".equalsIgnoreCase(current.getType())) {
                    current = findNext(current, edgeMap, nodeMap, ctx);
                    continue;
                }

                // 创建节点执行记录
                WorkflowNodeRunPo nodeRun = createNodeRun(run.getId(), current);

                try {
                    // END 节点 → 结束循环
                    if ("end".equalsIgnoreCase(current.getType())) {
                        NodeConfig.End endConfig = (NodeConfig.End) current.getConfig();
                        if (endConfig != null && endConfig.outputVariable() != null) {
                            finalOutput = ctx.get(endConfig.outputVariable());
                        }
                        completeNodeRun(nodeRun, null, System.currentTimeMillis() - nodeStartTime, ctx);
                        log.info("[workflow] end node reached, workflowId={}", workflowId);
                        break;
                    }

                    // 获取执行器
                    NodeExecutor executor = executorRegistry.get(current.getType());

                    // 解析类型化配置（config 为 null 时跳过，防御 DB 脏数据）
                    NodeConfigDef config = configParser.parse(current.getType(), current.getConfig());
                    if (config == null) {
                        log.warn("[workflow] node '{}' config is null, skipping", current.getName());
                        current = findNext(current, edgeMap, nodeMap, ctx);
                        continue;
                    }

                    // 构建 WorkflowNode
                    WorkflowNode wfNode = new WorkflowNode(
                            String.valueOf(current.getId()),
                            current.getId(),
                            current.getName(),
                            current.getType(),
                            null);

                    // 执行节点
                    executor.execute(wfNode, config, ctx);

                    // 更新节点执行记录为 SUCCESS
                    completeNodeRun(nodeRun, null, System.currentTimeMillis() - nodeStartTime, ctx);

                    // 找下一个节点
                    current = findNext(current, edgeMap, nodeMap, ctx);

                } catch (Exception e) {
                    // 节点执行失败 → 记录 FAILED，终止
                    long elapsed = System.currentTimeMillis() - nodeStartTime;
                    completeNodeRun(nodeRun, e.getMessage(), elapsed, ctx);
                    failRun(run, e.getMessage(), System.currentTimeMillis() - startTime);
                    log.error("[workflow] node '{}' failed: {}", current.getName(), e.getMessage());
                    throw new BizException(ErrorCode.INTERNAL_ERROR,
                            "工作流执行失败: " + e.getMessage());
                }
            }

            // ─── 7. 检查步数上限（current 为 null 表示无出边，自然结束） ───
            if (current != null && stepCount >= MAX_STEPS) {
                failRun(run, "超过最大执行步数 " + MAX_STEPS, System.currentTimeMillis() - startTime);
                throw new BizException(ErrorCode.INTERNAL_ERROR, "工作流执行超过最大步数");
            }

            // ─── 8. 完成 ───
            long elapsed = System.currentTimeMillis() - startTime;
            completeRun(run, finalOutput, elapsed);
            log.info("[workflow] complete: workflowId={}, elapsed={}ms", workflowId, elapsed);

        } catch (BizException e) {
            if (!"SUCCESS".equals(run.getStatus())) {
                failRun(run, e.getMessage(), System.currentTimeMillis() - startTime);
            }
            throw e;
        } catch (Exception e) {
            failRun(run, e.getMessage(), System.currentTimeMillis() - startTime);
            log.error("[workflow] unexpected error: workflowId={}", workflowId, e);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "工作流执行异常: " + e.getMessage());
        }

        return finalOutput;
    }

    // ========== 查找节点 ==========

    /** 找 START 节点。 */
    private WorkflowNodePo findStart(List<WorkflowNodePo> nodes) {
        return nodes.stream()
                .filter(n -> "start".equalsIgnoreCase(n.getType()))
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.BAD_REQUEST, "工作流没有 START 节点"));
    }

    /**
     * 找下一个节点。
     * <p>
     * CONDITION 节点：从 ctx 取布尔结果，匹配 sourceLabel = "true"/"false" 的边。
     * 其他节点：先走无条件边（sourceLabel IS NULL），无匹配时取第一条。
     */
    private WorkflowNodePo findNext(WorkflowNodePo current,
                                    Map<Long, List<WorkflowEdgePo>> edgeMap,
                                    Map<Long, WorkflowNodePo> nodeMap,
                                    ExecutionContext ctx) {
        List<WorkflowEdgePo> outEdges = edgeMap.get(current.getId());
        if (outEdges == null || outEdges.isEmpty()) return null;

        WorkflowEdgePo targetEdge;

        if ("condition".equalsIgnoreCase(current.getType())) {
            String conditionValue = ctx.get("_condition_result");
            targetEdge = outEdges.stream()
                    .filter(e -> conditionValue != null && conditionValue.equals(e.getSourceLabel()))
                    .findFirst()
                    .orElse(null);
            if (targetEdge == null) {
                targetEdge = outEdges.stream()
                        .filter(e -> e.getSourceLabel() == null)
                        .findFirst()
                        .orElse(outEdges.get(0));
            }
        } else {
            targetEdge = outEdges.stream()
                    .filter(e -> e.getSourceLabel() == null)
                    .findFirst()
                    .orElse(outEdges.get(0));
        }

        if (targetEdge == null) return null;

        WorkflowNodePo next = nodeMap.get(targetEdge.getTargetNodeId());
        if (next == null) {
            throw new BizException(ErrorCode.INTERNAL_ERROR,
                    "目标节点不存在: id=" + targetEdge.getTargetNodeId());
        }
        return next;
    }

    // ========== 执行记录持久化 ==========

    private WorkflowRunPo createRun(Long workflowId, String userMessage) {
        WorkflowRunPo run = new WorkflowRunPo();
        run.setWorkflowId(workflowId);
        run.setStatus("RUNNING");
        run.setInput(userMessage);
        run.setCreatedAt(LocalDateTime.now());
        try {
            runMapper.insert(run);
        } catch (Exception e) {
            log.warn("[workflow] failed to insert run record", e);
        }
        return run;
    }

    private WorkflowNodeRunPo createNodeRun(Long runId, WorkflowNodePo node) {
        WorkflowNodeRunPo nodeRun = new WorkflowNodeRunPo();
        nodeRun.setWorkflowRunId(runId);
        nodeRun.setNodeKey(String.valueOf(node.getId()));
        nodeRun.setNodeType(node.getType());
        nodeRun.setStatus("RUNNING");
        nodeRun.setCreatedAt(LocalDateTime.now());
        try {
            nodeRunMapper.insert(nodeRun);
        } catch (Exception e) {
            log.warn("[workflow] failed to insert node run record", e);
        }
        return nodeRun;
    }

    private void completeNodeRun(WorkflowNodeRunPo nodeRun, String error,
                                  long elapsedMs, ExecutionContext ctx) {
        nodeRun.setStatus(error != null ? "FAILED" : "SUCCESS");
        nodeRun.setError(error);
        nodeRun.setElapsedMs((int) elapsedMs);
        nodeRun.setFinishedAt(LocalDateTime.now());
        if (ctx != null) {
            try {
                nodeRun.setOutputs(objectMapper.writeValueAsString(ctx.snapshot()));
            } catch (Exception e) {
                log.warn("[workflow] failed to serialize ctx snapshot", e);
            }
        }
        try {
            nodeRunMapper.updateById(nodeRun);
        } catch (Exception e) {
            log.warn("[workflow] failed to update node run record", e);
        }
    }

    private void completeRun(WorkflowRunPo run, String output, long elapsedMs) {
        run.setStatus("SUCCESS");
        run.setOutput(output);
        run.setElapsedMs((int) elapsedMs);
        run.setFinishedAt(LocalDateTime.now());
        try {
            runMapper.updateById(run);
        } catch (Exception e) {
            log.warn("[workflow] failed to update run record", e);
        }
    }

    private void failRun(WorkflowRunPo run, String error, long elapsedMs) {
        run.setStatus("FAILED");
        run.setError(error);
        run.setElapsedMs((int) elapsedMs);
        run.setFinishedAt(LocalDateTime.now());
        try {
            runMapper.updateById(run);
        } catch (Exception e) {
            log.warn("[workflow] failed to fail run record", e);
        }
    }
}
