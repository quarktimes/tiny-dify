package com.dify.modules.agent.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import com.dify.common.web.PageHelper;
import com.dify.common.web.PageResult;
import com.dify.modules.agent.service.AgentService;
import com.dify.modules.agent.dto.*;
import com.dify.modules.agent.entity.AgentPo;
import com.dify.modules.agent.entity.AgentToolBindPo;
import com.dify.modules.agent.mapper.AgentMapper;
import com.dify.modules.agent.mapper.AgentToolBindMapper;
import com.dify.modules.mcp.service.McpServerService;
import com.dify.modules.mcp.dto.McpToolVo;
import com.dify.modules.provider.service.ProviderService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class AgentServiceImpl implements AgentService {

    private final AgentMapper agentMapper;
    private final AgentToolBindMapper agentToolBindMapper;
    private final ProviderService providerService;
    private final McpServerService mcpServerService;

    @Override
    @CacheEvict(cacheNames = "agent-cache", allEntries = true, beforeInvocation = true)
    public AgentDetailResponse create(AgentCreateRequest request) {
        checkNameUnique(null, request.getName());

        AgentPo po = new AgentPo();
        po.setName(request.getName());
        po.setDescription(request.getDescription());
        po.setSystemPrompt(request.getSystemPrompt());
        po.setProviderId(request.getProviderId());
        po.setModelName(request.getModelName());
        po.setTemperature(request.getTemperature() != null ? request.getTemperature() : BigDecimal.valueOf(0.7));
        po.setTopP(request.getTopP() != null ? request.getTopP() : BigDecimal.valueOf(1.0));
        po.setMaxTokens(request.getMaxTokens() != null ? request.getMaxTokens() : 2048);
        po.setMaxContextTurns(request.getMaxContextTurns() != null ? request.getMaxContextTurns() : 20);
        po.setEnabled(true);
        po.setSortOrder(0);
        po.setWorkflowId(request.getWorkflowId());

        agentMapper.insert(po);

        if (request.getToolIds() != null && !request.getToolIds().isEmpty()) {
            mcpServerService.validateToolBindings(request.getToolIds());
            for (Long toolId : request.getToolIds()) {
                AgentToolBindPo bind = new AgentToolBindPo();
                bind.setAgentId(po.getId());
                bind.setToolId(toolId);
                agentToolBindMapper.insert(bind);
            }
        }

        return getDetail(po.getId());
    }

    @Override
    public PageResult<AgentListVo> list(AgentListQuery query) {
        Page<AgentPo> page = PageHelper.toPage(query.getPage(), query.getSize());

        var wrapper = Wrappers.<AgentPo>lambdaQuery()
                .like(query.getKeyword() != null, AgentPo::getName, query.getKeyword())
                .eq(query.getEnabled() != null, AgentPo::getEnabled, query.getEnabled())
                .orderByAsc(AgentPo::getSortOrder);

        IPage<AgentPo> result = agentMapper.selectPage(page, wrapper);
        List<AgentPo> records = result.getRecords();

        if (records.isEmpty()) {
            return PageResult.ok(Collections.emptyList(), 0L, (int) result.getCurrent(), (int) result.getSize());
        }

        // 批量查询 provider 名称（防 N+1）
        Set<Long> providerIds = records.stream()
                .map(AgentPo::getProviderId)
                .collect(Collectors.toSet());
        Map<Long, String> providerNameMap = providerService.getProviderNameMap(providerIds);

        // 批量统计工具数（防 N+1）
        List<Long> agentIds = records.stream().map(AgentPo::getId).collect(Collectors.toList());
        Map<Long, Long> toolCountMap = agentToolBindMapper.selectList(
                Wrappers.<AgentToolBindPo>lambdaQuery().in(AgentToolBindPo::getAgentId, agentIds))
                .stream().collect(Collectors.groupingBy(AgentToolBindPo::getAgentId, Collectors.counting()));

        List<AgentListVo> vos = records.stream().map(po -> {
            AgentListVo vo = new AgentListVo();
            vo.setId(po.getId());
            vo.setName(po.getName());
            vo.setDescription(po.getDescription());
            vo.setProviderId(po.getProviderId());
            vo.setProviderName(providerNameMap.getOrDefault(po.getProviderId(), ""));
            vo.setModelName(po.getModelName());
            vo.setEnabled(po.getEnabled());
            vo.setToolCount(toolCountMap.getOrDefault(po.getId(), 0L).intValue());
            vo.setCreatedAt(po.getCreatedAt());
            return vo;
        }).collect(Collectors.toList());

        return PageResult.ok(vos, result.getTotal(), (int) result.getCurrent(), (int) result.getSize());
    }

    @Override
    @CacheEvict(cacheNames = "agent-cache", allEntries = true)
    public AgentDetailResponse update(Long id, AgentUpdateRequest request) {
        AgentPo po = agentMapper.selectById(id);
        if (po == null) {
            throw new BizException(ErrorCode.AGENT_NOT_FOUND);
        }

        if (request.getName() != null) {
            checkNameUnique(id, request.getName());
            po.setName(request.getName());
        }
        if (request.getDescription() != null) po.setDescription(request.getDescription());
        if (request.getSystemPrompt() != null) po.setSystemPrompt(request.getSystemPrompt());
        if (request.getProviderId() != null) po.setProviderId(request.getProviderId());
        if (request.getModelName() != null) po.setModelName(request.getModelName());
        if (request.getTemperature() != null) po.setTemperature(request.getTemperature());
        if (request.getTopP() != null) po.setTopP(request.getTopP());
        if (request.getMaxTokens() != null) po.setMaxTokens(request.getMaxTokens());
        if (request.getMaxContextTurns() != null) po.setMaxContextTurns(request.getMaxContextTurns());
        if (request.getWorkflowId() != null) po.setWorkflowId(request.getWorkflowId());

        agentMapper.updateById(po);

        // 全量替换工具绑定
        if (request.getToolIds() != null) {
            mcpServerService.validateToolBindings(request.getToolIds());
            agentToolBindMapper.delete(Wrappers.<AgentToolBindPo>lambdaQuery()
                    .eq(AgentToolBindPo::getAgentId, id));
            for (Long toolId : request.getToolIds()) {
                AgentToolBindPo bind = new AgentToolBindPo();
                bind.setAgentId(id);
                bind.setToolId(toolId);
                agentToolBindMapper.insert(bind);
            }
        }

        return getDetail(id);
    }

    @Override
    @CacheEvict(cacheNames = "agent-cache", allEntries = true)
    public void delete(Long id) {
        AgentPo po = agentMapper.selectById(id);
        if (po == null) {
            throw new BizException(ErrorCode.AGENT_NOT_FOUND);
        }
        agentMapper.deleteById(id);
    }

    @Override
    @Cacheable(cacheNames = "agent-cache", key = "'detail:' + #id")
    public AgentDetailResponse getDetail(Long id) {
        AgentPo po = agentMapper.selectById(id);
        if (po == null) {
            throw new BizException(ErrorCode.AGENT_NOT_FOUND);
        }

        List<AgentToolBindPo> binds = agentToolBindMapper.selectList(
                Wrappers.<AgentToolBindPo>lambdaQuery()
                        .eq(AgentToolBindPo::getAgentId, id));

        return toDetailResponse(po, binds);
    }

    @Override
    @CacheEvict(cacheNames = "agent-cache", allEntries = true)
    public AgentDetailResponse putTools(Long agentId, List<Long> toolIds) {
        AgentPo po = agentMapper.selectById(agentId);
        if (po == null) {
            throw new BizException(ErrorCode.AGENT_NOT_FOUND);
        }

        if (toolIds != null && toolIds.size() > 10) {
            throw new BizException(ErrorCode.BAD_REQUEST, "一个 Agent 最多绑定 10 个工具");
        }

        // 校验工具合法性（存在性 + MCP Server 启用状态）
        mcpServerService.validateToolBindings(toolIds);

        // 全量替换
        agentToolBindMapper.delete(Wrappers.<AgentToolBindPo>lambdaQuery()
                .eq(AgentToolBindPo::getAgentId, agentId));

        if (toolIds != null && !toolIds.isEmpty()) {
            for (Long toolId : toolIds) {
                AgentToolBindPo bind = new AgentToolBindPo();
                bind.setAgentId(agentId);
                bind.setToolId(toolId);
                agentToolBindMapper.insert(bind);
            }
        }

        return getDetail(agentId);
    }

    private AgentDetailResponse toDetailResponse(AgentPo po, List<AgentToolBindPo> binds) {
        AgentDetailResponse resp = new AgentDetailResponse();
        resp.setId(po.getId());
        resp.setName(po.getName());
        resp.setDescription(po.getDescription());
        resp.setSystemPrompt(po.getSystemPrompt());
        resp.setProviderId(po.getProviderId());
        resp.setModelName(po.getModelName());
        resp.setTemperature(po.getTemperature());
        resp.setTopP(po.getTopP());
        resp.setMaxTokens(po.getMaxTokens());
        resp.setMaxContextTurns(po.getMaxContextTurns());
        resp.setEnabled(po.getEnabled());
        resp.setSortOrder(po.getSortOrder());
        resp.setWorkflowId(po.getWorkflowId());
        resp.setCreatedAt(po.getCreatedAt());
        resp.setUpdatedAt(po.getUpdatedAt());

        if (binds != null && !binds.isEmpty()) {
            List<Long> toolIds = binds.stream()
                    .map(AgentToolBindPo::getToolId)
                    .collect(Collectors.toList());
            List<McpToolVo> toolVos = mcpServerService.listToolsByIds(toolIds);
            Map<Long, McpToolVo> toolMap = toolVos.stream()
                    .collect(Collectors.toMap(McpToolVo::getId, Function.identity()));

            resp.setTools(binds.stream().map(b -> {
                AgentDetailResponse.AgentTool at = new AgentDetailResponse.AgentTool();
                at.setId(b.getId());
                at.setToolId(b.getToolId());
                McpToolVo tv = toolMap.get(b.getToolId());
                if (tv != null) {
                    at.setToolName(tv.getName());
                    at.setMcpServerId(tv.getMcpServerId());
                    at.setMcpServerName(tv.getMcpServerName());
                }
                return at;
            }).collect(Collectors.toList()));
        } else {
            resp.setTools(Collections.emptyList());
        }

        return resp;
    }

    private void checkNameUnique(Long excludeId, String name) {
        var wrapper = Wrappers.<AgentPo>lambdaQuery()
                .eq(AgentPo::getName, name);
        if (excludeId != null) {
            wrapper.ne(AgentPo::getId, excludeId);
        }
        if (agentMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.ALREADY_EXISTS, "Agent 名称已存在");
        }
    }
}
