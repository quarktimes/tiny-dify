package com.dify.modules.mcp.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.dify.common.web.PageResult;
import com.dify.common.web.Result;
import com.dify.modules.mcp.service.McpClientService;
import com.dify.modules.mcp.service.McpServerService;
import com.dify.modules.mcp.dto.*;
import com.dify.modules.mcp.dto.McpServerVo;
import com.dify.modules.mcp.entity.McpServerPo;
import com.dify.modules.mcp.mapper.McpServerMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/mcp-servers")
@RequiredArgsConstructor
public class McpServerController {

    private final McpServerService mcpServerService;
    private final McpServerMapper mcpServerMapper;
    private final McpClientService mcpClientService;

    /**
     * 创建 MCP Server。
     */
    @PostMapping
    public Result<McpServerDetailVo> create(@RequestBody McpServerCreateRequest request) {
        return Result.ok(mcpServerService.create(request));
    }

    /**
     * 分页查询列表。
     */
    @GetMapping
    public PageResult<McpServerListVo> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Boolean enabled) {
        return mcpServerService.list(page, size, name, enabled);
    }

    /**
     * 获取所有已启用的 Server（供 Agent 下拉选择，无分页）。
     */
    @GetMapping("/options")
    public Result<List<McpServerVo>> listOptions() {
        var list = mcpServerMapper.selectList(
                Wrappers.<McpServerPo>lambdaQuery()
                        .eq(McpServerPo::getEnabled, true));
        List<McpServerVo> vos = list.stream().map(po -> {
            McpServerVo vo = new McpServerVo();
            vo.setId(po.getId());
            vo.setName(po.getName());
            vo.setDescription(po.getDescription());
            return vo;
        }).collect(Collectors.toList());
        return Result.ok(vos);
    }

    /**
     * 查询详情（含工具列表）。
     */
    @GetMapping("/{id}")
    public Result<McpServerDetailVo> getDetail(@PathVariable Long id) {
        return Result.ok(mcpServerService.getDetail(id));
    }

    /**
     * 更新 MCP Server。
     */
    @PutMapping("/{id}")
    public Result<McpServerDetailVo> update(@PathVariable Long id,
                                            @RequestBody McpServerUpdateRequest request) {
        return Result.ok(mcpServerService.update(id, request));
    }

    /**
     * 删除 MCP Server。有关联 Agent 绑定时拒绝删除。
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        mcpServerService.delete(id);
        return Result.ok();
    }

    /**
     * 测试连通性，成功时将工具列表同步到 t_mcp_tool 表。
     */
    @PostMapping("/{id}/test")
    public Result<String> testConnection(@PathVariable Long id) {
        String msg = mcpServerService.testConnection(id);
        return Result.ok(msg);
    }

    /**
     * 调试调用工具。实时连接 MCP Server 执行工具，返回结果和执行耗时。
     */
    @PostMapping("/{id}/debug")
    public Result<McpServerDebugResponse> debug(@PathVariable Long id,
                                                 @RequestBody McpServerDebugRequest request) {
        long start = System.currentTimeMillis();
        String result = mcpClientService.callTool(id, request.getToolName(), request.getArguments());
        long elapsedMs = System.currentTimeMillis() - start;
        return Result.ok(new McpServerDebugResponse(result, elapsedMs));
    }
}