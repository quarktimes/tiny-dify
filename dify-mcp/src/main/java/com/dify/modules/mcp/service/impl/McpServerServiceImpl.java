package com.dify.modules.mcp.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import com.dify.common.web.PageHelper;
import com.dify.common.web.PageResult;
import com.dify.modules.mcp.service.McpServerService;
import com.dify.modules.mcp.dto.*;
import com.dify.modules.mcp.entity.McpServerPo;
import com.dify.modules.mcp.entity.McpToolPo;
import com.dify.modules.mcp.mapper.McpServerMapper;
import com.dify.modules.mcp.mapper.McpToolMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class McpServerServiceImpl implements McpServerService {

    private final McpServerMapper mcpServerMapper;
    private final McpToolMapper mcpToolMapper;
    private final ObjectMapper objectMapper;

    public McpServerServiceImpl(McpServerMapper mcpServerMapper,
                                McpToolMapper mcpToolMapper,
                                ObjectMapper objectMapper) {
        this.mcpServerMapper = mcpServerMapper;
        this.mcpToolMapper = mcpToolMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public McpServerDetailVo create(McpServerCreateRequest request) {
        McpServerPo po = new McpServerPo();
        po.setName(request.getName());
        po.setDescription(request.getDescription());
        po.setProtocol("sse");
        po.setUrl(request.getUrl());
        po.setConfig(request.getConfig());
        po.setEnabled(request.getEnabled() != null ? request.getEnabled() : true);
        mcpServerMapper.insert(po);

        log.info("[mcp] server created: id={}, name={}", po.getId(), po.getName());
        return toDetailVo(po, Collections.emptyList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public McpServerDetailVo update(Long id, McpServerUpdateRequest request) {
        McpServerPo po = mcpServerMapper.selectById(id);
        if (po == null) {
            throw new BizException(ErrorCode.MCP_SERVER_NOT_FOUND);
        }

        if (request.getName() != null) po.setName(request.getName());
        if (request.getDescription() != null) po.setDescription(request.getDescription());
        if (request.getUrl() != null) po.setUrl(request.getUrl());
        if (request.getConfig() != null) po.setConfig(request.getConfig());
        if (request.getEnabled() != null) po.setEnabled(request.getEnabled());

        mcpServerMapper.updateById(po);

        List<McpToolPo> tools = mcpToolMapper.selectList(
                Wrappers.<McpToolPo>lambdaQuery()
                        .eq(McpToolPo::getMcpServerId, id)
                        .orderByAsc(McpToolPo::getId));
        return toDetailVo(po, tools != null ? tools : Collections.emptyList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        McpServerPo po = mcpServerMapper.selectById(id);
        if (po == null) {
            throw new BizException(ErrorCode.MCP_SERVER_NOT_FOUND);
        }

        int refCount = mcpServerMapper.countAgentToolsByMcpServerId(id);
        if (refCount > 0) {
            throw new BizException(ErrorCode.MCP_TOOL_IN_USE,
                    "该 MCP Server 下有 " + refCount + " 个工具已被 Agent 绑定，请先解绑");
        }

        mcpServerMapper.deleteById(id);
        log.info("[mcp] server deleted: id={}", id);
    }

    @Override
    public McpServerDetailVo getDetail(Long id) {
        McpServerPo po = mcpServerMapper.selectById(id);
        if (po == null) {
            throw new BizException(ErrorCode.MCP_SERVER_NOT_FOUND);
        }

        List<McpToolPo> tools = mcpToolMapper.selectList(
                Wrappers.<McpToolPo>lambdaQuery()
                        .eq(McpToolPo::getMcpServerId, id)
                        .orderByAsc(McpToolPo::getId));

        return toDetailVo(po, tools != null ? tools : Collections.emptyList());
    }

    @Override
    public PageResult<McpServerListVo> list(int page, int size, String name, Boolean enabled) {
        Page<McpServerPo> p = PageHelper.toPage(page, size);

        var wrapper = Wrappers.<McpServerPo>lambdaQuery()
                .like(name != null && !name.isBlank(), McpServerPo::getName, name)
                .eq(enabled != null, McpServerPo::getEnabled, enabled)
                .orderByAsc(McpServerPo::getId);

        IPage<McpServerPo> result = mcpServerMapper.selectPage(p, wrapper);
        List<McpServerPo> records = result.getRecords();

        if (records.isEmpty()) {
            return PageResult.ok(Collections.emptyList(), 0L, (int) result.getCurrent(), (int) result.getSize());
        }

        List<Long> ids = records.stream().map(McpServerPo::getId).collect(Collectors.toList());
        var toolCounts = mcpToolMapper.selectList(
                        Wrappers.<McpToolPo>lambdaQuery()
                                .in(McpToolPo::getMcpServerId, ids))
                .stream()
                .collect(Collectors.groupingBy(McpToolPo::getMcpServerId, Collectors.counting()));

        List<McpServerListVo> vos = records.stream().map(po -> {
            McpServerListVo vo = new McpServerListVo();
            vo.setId(po.getId());
            vo.setName(po.getName());
            vo.setDescription(po.getDescription());
            vo.setProtocol(po.getProtocol());
            vo.setUrl(po.getUrl());
            vo.setEnabled(po.getEnabled());
            vo.setToolCount(toolCounts.getOrDefault(po.getId(), 0L).intValue());
            vo.setCreatedAt(po.getCreatedAt());
            return vo;
        }).collect(Collectors.toList());

        return PageResult.ok(vos, result.getTotal(), (int) result.getCurrent(), (int) result.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String testConnection(Long id) {
        McpServerPo server = mcpServerMapper.selectById(id);
        if (server == null) {
            throw new BizException(ErrorCode.MCP_SERVER_NOT_FOUND);
        }
        if (!Boolean.TRUE.equals(server.getEnabled())) {
            throw new BizException(ErrorCode.MCP_SERVER_CONNECT_FAILED, "已禁用的 Server 无法测试连通性");
        }

        try (McpSyncClient client = createClient(server)) {
            McpSchema.ListToolsResult result = client.listTools();

            mcpToolMapper.delete(Wrappers.<McpToolPo>lambdaQuery()
                    .eq(McpToolPo::getMcpServerId, id));

            List<McpSchema.Tool> tools = result.tools();
            if (tools != null) {
                for (McpSchema.Tool tool : tools) {
                    McpToolPo po = new McpToolPo();
                    po.setMcpServerId(id);
                    po.setName(tool.name());
                    po.setDescription(tool.description());
                    po.setInputSchema(tool.inputSchema() != null
                            ? objectMapper.writeValueAsString(tool.inputSchema())
                            : null);
                    mcpToolMapper.insert(po);
                }
            }

            int count = tools != null ? tools.size() : 0;
            log.info("[mcp] test connection OK: serverId={}, tools={}", id, count);
            return "连接成功，发现 " + count + " 个工具";

        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("[mcp] test connection failed: serverId={}", id, e);
            throw new BizException(ErrorCode.MCP_SERVER_CONNECT_FAILED, "连接失败: " + e.getMessage());
        }
    }

    @Override
    public void validateToolBindings(List<Long> toolIds) {
        if (toolIds == null || toolIds.isEmpty()) return;

        Set<Long> distinctIds = Set.copyOf(toolIds);

        // 批量查询工具
        List<McpToolPo> tools = mcpToolMapper.selectList(
                Wrappers.<McpToolPo>lambdaQuery()
                        .in(McpToolPo::getId, distinctIds));
        if (tools.size() != distinctIds.size()) {
            throw new BizException(ErrorCode.MCP_TOOL_CALL_FAILED, "部分工具不存在或已删除");
        }

        // 查询对应 MCP Server 是否启用
        Set<Long> serverIds = tools.stream()
                .map(McpToolPo::getMcpServerId)
                .collect(Collectors.toSet());
        List<McpServerPo> servers = mcpServerMapper.selectList(
                Wrappers.<McpServerPo>lambdaQuery()
                        .in(McpServerPo::getId, serverIds));
        for (McpServerPo server : servers) {
            if (!Boolean.TRUE.equals(server.getEnabled())) {
                throw new BizException(ErrorCode.MCP_TOOL_IN_USE,
                        "MCP Server「" + server.getName() + "」已禁用，无法绑定其工具");
            }
        }
    }

    @Override
    public List<McpToolVo> listAllEnabledTools() {
        List<McpServerPo> servers = mcpServerMapper.selectList(
                Wrappers.<McpServerPo>lambdaQuery()
                        .eq(McpServerPo::getEnabled, true));

        if (servers.isEmpty()) return Collections.emptyList();

        Set<Long> serverIds = servers.stream().map(McpServerPo::getId).collect(Collectors.toSet());
        Map<Long, String> serverNameMap = servers.stream()
                .collect(Collectors.toMap(McpServerPo::getId, McpServerPo::getName));

        return mcpToolMapper.selectList(
                        Wrappers.<McpToolPo>lambdaQuery()
                                .in(McpToolPo::getMcpServerId, serverIds)
                                .orderByAsc(McpToolPo::getId))
                .stream()
                .map(t -> toToolVo(t, serverNameMap.get(t.getMcpServerId())))
                .collect(Collectors.toList());
    }

    @Override
    public List<McpToolVo> listToolsByIds(Collection<Long> toolIds) {
        if (toolIds == null || toolIds.isEmpty()) return Collections.emptyList();

        List<McpToolPo> tools = mcpToolMapper.selectList(
                Wrappers.<McpToolPo>lambdaQuery()
                        .in(McpToolPo::getId, toolIds));

        if (tools.isEmpty()) return Collections.emptyList();

        Set<Long> serverIds = tools.stream()
                .map(McpToolPo::getMcpServerId)
                .collect(Collectors.toSet());
        Map<Long, String> serverNameMap = mcpServerMapper.selectList(
                        Wrappers.<McpServerPo>lambdaQuery()
                                .in(McpServerPo::getId, serverIds))
                .stream()
                .collect(Collectors.toMap(McpServerPo::getId, McpServerPo::getName));

        return tools.stream()
                .map(t -> toToolVo(t, serverNameMap.get(t.getMcpServerId())))
                .collect(Collectors.toList());
    }

    // ========== 私有方法 ==========

    private McpSyncClient createClient(McpServerPo server) {
        HttpClientSseClientTransport transport = HttpClientSseClientTransport.builder(server.getUrl())
                .connectTimeout(Duration.ofSeconds(10))
                .customizeClient(b -> b.proxy(java.net.ProxySelector.of(null)))
                .build();
        return McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(30))
                .initializationTimeout(Duration.ofSeconds(30))
                .clientInfo(new McpSchema.Implementation("Hify", "1.0.0"))
                .build();
    }

    private McpToolVo toToolVo(McpToolPo po, String serverName) {
        McpToolVo vo = new McpToolVo();
        vo.setId(po.getId());
        vo.setName(po.getName());
        vo.setDescription(po.getDescription());
        vo.setInputSchema(po.getInputSchema());
        vo.setMcpServerId(po.getMcpServerId());
        vo.setMcpServerName(serverName);
        return vo;
    }

    private McpServerDetailVo toDetailVo(McpServerPo po, List<McpToolPo> tools) {
        McpServerDetailVo vo = new McpServerDetailVo();
        vo.setId(po.getId());
        vo.setName(po.getName());
        vo.setDescription(po.getDescription());
        vo.setProtocol(po.getProtocol());
        vo.setUrl(po.getUrl());
        vo.setConfig(po.getConfig());
        vo.setEnabled(po.getEnabled());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setTools(tools.stream().map(t -> {
            McpToolVo toolVo = new McpToolVo();
            toolVo.setId(t.getId());
            toolVo.setName(t.getName());
            toolVo.setDescription(t.getDescription());
            toolVo.setInputSchema(t.getInputSchema());
            return toolVo;
        }).collect(Collectors.toList()));
        return vo;
    }
}
