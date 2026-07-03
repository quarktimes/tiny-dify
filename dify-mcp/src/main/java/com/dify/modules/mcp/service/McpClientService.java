package com.dify.modules.mcp.service;

import com.dify.modules.mcp.dto.McpToolVo;

import java.util.List;
import java.util.Map;

public interface McpClientService {

    /**
     * 调用 MCP Server 上的工具。
     *
     * @param mcpServerId MCP Server ID
     * @param toolName    工具名称
     * @param arguments   参数
     * @return 工具执行结果（TextContent 拼接）
     */
    String callTool(Long mcpServerId, String toolName, Map<String, Object> arguments);

    /**
     * 获取 MCP Server 上的工具列表（走 MCP 协议实时查询）。
     *
     * @param mcpServerId MCP Server ID
     * @return 工具列表
     */
    List<McpToolVo> listTools(Long mcpServerId);
}
