package com.dify.modules.mcp.controller;

import com.dify.common.web.Result;
import com.dify.modules.mcp.service.McpServerService;
import com.dify.modules.mcp.dto.McpToolVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/mcp-tools")
@RequiredArgsConstructor
public class McpToolController {

    private final McpServerService mcpServerService;

    /**
     * 获取所有已启用 MCP Server 下的工具列表（供 Agent 工具绑定界面使用）。
     */
    @GetMapping
    public Result<List<McpToolVo>> listEnabledTools() {
        return Result.ok(mcpServerService.listAllEnabledTools());
    }
}
