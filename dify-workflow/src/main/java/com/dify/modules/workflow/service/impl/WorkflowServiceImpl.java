package com.dify.modules.workflow.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import com.dify.common.web.PageResult;
import com.dify.modules.workflow.service.NodeConfig;
import com.dify.modules.workflow.service.WorkflowService;
import com.dify.modules.workflow.dto.WorkflowDetailResponse;
import com.dify.modules.workflow.dto.WorkflowEdgeDto;
import com.dify.modules.workflow.dto.WorkflowNodeDto;
import com.dify.modules.workflow.dto.WorkflowSaveRequest;
import com.dify.modules.workflow.entity.WorkflowEdgePo;
import com.dify.modules.workflow.entity.WorkflowNodePo;
import com.dify.modules.workflow.entity.WorkflowPo;
import com.dify.modules.workflow.mapper.WorkflowEdgeMapper;
import com.dify.modules.workflow.mapper.WorkflowNodeMapper;
import com.dify.modules.workflow.mapper.WorkflowMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowServiceImpl implements WorkflowService {

    private final WorkflowMapper workflowMapper;
    private final WorkflowNodeMapper nodeMapper;
    private final WorkflowEdgeMapper edgeMapper;

    // ========== 创建 ==========

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WorkflowDetailResponse create(WorkflowSaveRequest request) {
        WorkflowPo workflow = new WorkflowPo();
        workflow.setName(request.getName());
        workflow.setDescription(request.getDescription());
        workflow.setStatus(request.getStatus() != null ? request.getStatus() : "draft");
        workflowMapper.insert(workflow);

        Map<String, Long> nodeKeyToId = new HashMap<>();
        List<WorkflowNodePo> nodePos = new ArrayList<>();
        if (request.getNodes() != null) {
            for (WorkflowNodeDto dto : request.getNodes()) {
                WorkflowNodePo po = toNodePo(workflow.getId(), dto);
                nodeMapper.insert(po);
                nodePos.add(po);
                if (dto.getNodeKey() != null) {
                    nodeKeyToId.put(dto.getNodeKey(), po.getId());
                }
            }
        }

        if (request.getEdges() != null) {
            for (WorkflowEdgeDto dto : request.getEdges()) {
                WorkflowEdgePo po = toEdgePo(workflow.getId(), dto, nodeKeyToId);
                edgeMapper.insert(po);
            }
        }

        log.info("[workflow] created: id={}, name={}, nodes={}, edges={}",
                workflow.getId(), workflow.getName(),
                request.getNodes() != null ? request.getNodes().size() : 0,
                request.getEdges() != null ? request.getEdges().size() : 0);

        return buildDetail(workflow, nodePos, request.getEdges() != null ? request.getEdges().size() : 0);
    }

    // ========== 分页查询 ==========

    @Override
    public PageResult<WorkflowPo> list(String name, int page, int size) {
        Page<WorkflowPo> p = new Page<>(page, size);
        workflowMapper.selectPage(p,
                Wrappers.<WorkflowPo>lambdaQuery()
                        .like(name != null && !name.isBlank(), WorkflowPo::getName, name)
                        .orderByDesc(WorkflowPo::getUpdatedAt));
        return PageResult.ok(p.getRecords(), p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    // ========== 查询详情 ==========

    @Override
    public WorkflowDetailResponse getDetail(Long id) {
        WorkflowPo workflow = getWorkflow(id);
        List<WorkflowNodePo> nodes = nodeMapper.selectByWorkflowId(id);
        List<WorkflowEdgePo> edges = edgeMapper.selectList(
                Wrappers.<WorkflowEdgePo>lambdaQuery()
                        .eq(WorkflowEdgePo::getWorkflowId, id)
                        .eq(WorkflowEdgePo::getDeleted, 0)
                        .orderByAsc(WorkflowEdgePo::getSortOrder)
                        .orderByAsc(WorkflowEdgePo::getId));
        return buildDetail(workflow, nodes, edges);
    }

    // ========== 更新（全量替换） ==========

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WorkflowDetailResponse update(Long id, WorkflowSaveRequest request) {
        WorkflowPo workflow = getWorkflow(id);

        workflow.setName(request.getName());
        workflow.setDescription(request.getDescription());
        if (request.getStatus() != null) {
            workflow.setStatus(request.getStatus());
        }
        workflowMapper.updateById(workflow);

        // 逻辑删除旧 nodes 和 edges
        nodeMapper.update(null,
                Wrappers.<WorkflowNodePo>lambdaUpdate()
                        .set(WorkflowNodePo::getDeleted, 1)
                        .eq(WorkflowNodePo::getWorkflowId, id));
        edgeMapper.update(null,
                Wrappers.<WorkflowEdgePo>lambdaUpdate()
                        .set(WorkflowEdgePo::getDeleted, 1)
                        .eq(WorkflowEdgePo::getWorkflowId, id));

        // 批量插入新 nodes
        Map<String, Long> nodeKeyToId = new HashMap<>();
        List<WorkflowNodePo> newNodes = new ArrayList<>();
        if (request.getNodes() != null) {
            for (WorkflowNodeDto dto : request.getNodes()) {
                WorkflowNodePo po = toNodePo(id, dto);
                nodeMapper.insert(po);
                newNodes.add(po);
                if (dto.getNodeKey() != null) {
                    nodeKeyToId.put(dto.getNodeKey(), po.getId());
                }
            }
        }

        if (request.getEdges() != null) {
            for (WorkflowEdgeDto dto : request.getEdges()) {
                WorkflowEdgePo po = toEdgePo(id, dto, nodeKeyToId);
                edgeMapper.insert(po);
            }
        }

        log.info("[workflow] updated: id={}, name={}", id, workflow.getName());
        return buildDetail(workflow, newNodes, request.getEdges() != null ? request.getEdges().size() : 0);
    }

    // ========== 删除（逻辑删除） ==========

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        getWorkflow(id);
        workflowMapper.deleteById(id);
        nodeMapper.update(null,
                Wrappers.<WorkflowNodePo>lambdaUpdate()
                        .set(WorkflowNodePo::getDeleted, 1)
                        .eq(WorkflowNodePo::getWorkflowId, id));
        edgeMapper.update(null,
                Wrappers.<WorkflowEdgePo>lambdaUpdate()
                        .set(WorkflowEdgePo::getDeleted, 1)
                        .eq(WorkflowEdgePo::getWorkflowId, id));
        log.info("[workflow] deleted: id={}", id);
    }

    // ========== 私有：转换 ==========

    private WorkflowPo getWorkflow(Long id) {
        WorkflowPo workflow = workflowMapper.selectById(id);
        if (workflow == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "工作流不存在");
        }
        return workflow;
    }

    /** 将 DTO 转换为 PO（Map 配置 → NodeConfig） */
    private WorkflowNodePo toNodePo(Long workflowId, WorkflowNodeDto dto) {
        WorkflowNodePo po = new WorkflowNodePo();
        po.setWorkflowId(workflowId);
        po.setName(dto.getName());
        po.setType(dto.getType());
        po.setConfig(convertConfig(dto.getType(), dto.getConfig()));
        po.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        return po;
    }

    /** 用户输入的 Map 配置 → 类型安全的 NodeConfig */
    private NodeConfig convertConfig(String type, Map<String, Object> raw) {
        if (raw == null || raw.isEmpty()) {
            // 无配置时根据类型返回默认值
            String t = type != null ? type.toLowerCase() : "";
            return switch (t) {
                case "start" -> new NodeConfig.Start();
                case "end" -> new NodeConfig.End(null);
                default -> throw new BizException(ErrorCode.BAD_REQUEST,
                        "节点类型 " + type + " 缺少配置");
            };
        }

        return switch (type.toLowerCase()) {
            case "start" -> new NodeConfig.Start();
            case "end" -> new NodeConfig.End(str(raw.get("outputVariable")));
            case "llm" -> new NodeConfig.LLM(
                    str(raw.get("prompt")),
                    str(raw.get("outputVariable")),
                    str(raw.get("model")),
                    raw.get("temperature") != null ? ((Number) raw.get("temperature")).doubleValue() : null,
                    raw.get("skipHistory") != null ? Boolean.TRUE.equals(raw.get("skipHistory")) : null
            );
            case "api_call" -> new NodeConfig.ApiCall(
                    str(raw.get("url")),
                    str(raw.get("method")),
                    null, // headers
                    str(raw.get("body")),
                    str(raw.get("outputVariable"))
            );
            case "condition" -> {
                String expr = str(raw.get("expression"));
                String variable = expr;
                if (variable != null && variable.startsWith("{{") && variable.endsWith("}}")) {
                    variable = variable.substring(2, variable.length() - 2).trim();
                }
                // cases 从边上的 condition 字段获取，这里不填充
                yield new NodeConfig.Condition(variable, null);
            }
            case "knowledge_retrieval" -> new NodeConfig.KnowledgeRetrieval(
                    null, // kbIds
                    raw.get("topK") != null ? ((Number) raw.get("topK")).intValue() : null,
                    raw.get("threshold") != null ? ((Number) raw.get("threshold")).doubleValue() : null,
                    str(raw.get("query")),
                    str(raw.get("outputVariable"))
            );
            default -> throw new BizException(ErrorCode.BAD_REQUEST,
                    "不支持的节点类型: " + type);
        };
    }

    /** NodeConfig → Map（API 响应时使用） */
    private Map<String, Object> configToMap(NodeConfig config) {
        if (config == null) return null;

        if (config instanceof NodeConfig.Start) {
            return Map.of("type", "start");
        }
        if (config instanceof NodeConfig.End c) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "end");
            m.put("outputVariable", c.outputVariable());
            return m;
        }
        if (config instanceof NodeConfig.LLM c) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "llm");
            m.put("prompt", c.prompt());
            m.put("outputVariable", c.outputVariable());
            m.put("model", c.model());
            m.put("temperature", c.temperature());
            return m;
        }
        if (config instanceof NodeConfig.ApiCall c) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "api_call");
            m.put("url", c.url());
            m.put("method", c.method());
            m.put("headers", c.headers());
            m.put("body", c.body());
            m.put("outputVariable", c.outputVariable());
            return m;
        }
        if (config instanceof NodeConfig.Condition c) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "condition");
            m.put("expression", "{{" + c.variable() + "}}");
            m.put("cases", c.cases());
            return m;
        }
        if (config instanceof NodeConfig.KnowledgeRetrieval c) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "knowledge_retrieval");
            m.put("kbIds", c.kbIds());
            m.put("topK", c.topK());
            m.put("threshold", c.threshold());
            m.put("query", c.query());
            m.put("outputVariable", c.outputVariable());
            return m;
        }
        throw new BizException(ErrorCode.INTERNAL_ERROR, "未知节点配置类型");
    }

    private WorkflowEdgePo toEdgePo(Long workflowId, WorkflowEdgeDto dto, Map<String, Long> nodeKeyMap) {
        WorkflowEdgePo po = new WorkflowEdgePo();
        po.setWorkflowId(workflowId);

        if (dto.getSourceNodeId() != null) {
            po.setSourceNodeId(dto.getSourceNodeId());
        } else if (dto.getSourceNodeKey() != null) {
            po.setSourceNodeId(nodeKeyMap.get(dto.getSourceNodeKey()));
        }

        if (dto.getTargetNodeId() != null) {
            po.setTargetNodeId(dto.getTargetNodeId());
        } else if (dto.getTargetNodeKey() != null) {
            po.setTargetNodeId(nodeKeyMap.get(dto.getTargetNodeKey()));
        }

        po.setSourceLabel(dto.getCondition());
        po.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        return po;
    }

    // ========== 私有：构建响应 ==========

    private WorkflowDetailResponse buildDetail(WorkflowPo workflow, List<WorkflowNodePo> nodes, List<WorkflowEdgePo> edges) {
        WorkflowDetailResponse resp = new WorkflowDetailResponse();
        resp.setId(workflow.getId());
        resp.setName(workflow.getName());
        resp.setDescription(workflow.getDescription());
        resp.setStatus(workflow.getStatus());
        resp.setCreatedAt(workflow.getCreatedAt());
        resp.setUpdatedAt(workflow.getUpdatedAt());
        resp.setNodes(nodes.stream().map(this::toNodeDto).collect(Collectors.toList()));
        resp.setEdges(edges.stream().map(this::toEdgeDto).collect(Collectors.toList()));
        return resp;
    }

    private WorkflowDetailResponse buildDetail(WorkflowPo workflow, List<WorkflowNodePo> nodes, int edgeCount) {
        WorkflowDetailResponse resp = new WorkflowDetailResponse();
        resp.setId(workflow.getId());
        resp.setName(workflow.getName());
        resp.setDescription(workflow.getDescription());
        resp.setStatus(workflow.getStatus());
        resp.setCreatedAt(workflow.getCreatedAt());
        resp.setUpdatedAt(workflow.getUpdatedAt());
        resp.setNodes(nodes.stream().map(this::toNodeDto).collect(Collectors.toList()));
        resp.setEdges(new ArrayList<>());
        return resp;
    }

    private WorkflowNodeDto toNodeDto(WorkflowNodePo po) {
        WorkflowNodeDto dto = new WorkflowNodeDto();
        dto.setId(po.getId());
        dto.setName(po.getName());
        dto.setType(po.getType());
        dto.setConfig(configToMap(po.getConfig()));
        dto.setSortOrder(po.getSortOrder());
        return dto;
    }

    private WorkflowEdgeDto toEdgeDto(WorkflowEdgePo po) {
        WorkflowEdgeDto dto = new WorkflowEdgeDto();
        dto.setId(po.getId());
        dto.setSourceNodeId(po.getSourceNodeId());
        dto.setTargetNodeId(po.getTargetNodeId());
        dto.setCondition(po.getSourceLabel());
        dto.setSortOrder(po.getSortOrder());
        return dto;
    }

    private static String str(Object v) {
        return v != null ? v.toString() : null;
    }
}
