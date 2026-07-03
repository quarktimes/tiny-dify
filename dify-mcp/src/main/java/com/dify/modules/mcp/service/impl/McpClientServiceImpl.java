package com.dify.modules.mcp.service.impl;

import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import com.dify.modules.mcp.service.McpClientService;
import com.dify.modules.mcp.dto.McpToolVo;
import com.dify.modules.mcp.entity.McpServerPo;
import com.dify.modules.mcp.mapper.McpServerMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class McpClientServiceImpl implements McpClientService {

    private final McpServerMapper mcpServerMapper;

    public McpClientServiceImpl(McpServerMapper mcpServerMapper) {
        this.mcpServerMapper = mcpServerMapper;
    }

    @Override
    public String callTool(Long mcpServerId, String toolName, Map<String, Object> arguments) {
        McpServerPo server = mcpServerMapper.selectById(mcpServerId);
        if (server == null) {
            throw new BizException(ErrorCode.MCP_SERVER_NOT_FOUND);
        }

        try (McpSyncClient client = createClient(server)) {
            McpSchema.CallToolResult result = client.callTool(
                    new McpSchema.CallToolRequest(toolName, arguments, null));

            if (Boolean.TRUE.equals(result.isError())) {
                String errorMsg = extractText(result);
                throw new BizException(ErrorCode.MCP_TOOL_CALL_FAILED,
                        errorMsg != null ? errorMsg : "工具调用返回错误");
            }

            String text = extractText(result);
            log.debug("[mcp] callTool OK: serverId={}, tool={}", mcpServerId, toolName);
            return text != null ? text : "";

        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("[mcp] callTool failed: serverId={}, tool={}", mcpServerId, toolName, e);
            throw new BizException(ErrorCode.MCP_TOOL_CALL_FAILED, "工具调用失败: " + e.getMessage());
        }
    }

    @Override
    public List<McpToolVo> listTools(Long mcpServerId) {
        McpServerPo server = mcpServerMapper.selectById(mcpServerId);
        if (server == null) {
            throw new BizException(ErrorCode.MCP_SERVER_NOT_FOUND);
        }

        try (McpSyncClient client = createClient(server)) {
            McpSchema.ListToolsResult result = client.listTools();

            return result.tools().stream().map(t -> {
                McpToolVo vo = new McpToolVo();
                vo.setName(t.name());
                vo.setDescription(t.description());
                vo.setInputSchema(t.inputSchema() != null ? t.inputSchema().toString() : null);
                return vo;
            }).collect(Collectors.toList());

        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("[mcp] listTools failed: serverId={}", mcpServerId, e);
            throw new BizException(ErrorCode.MCP_SERVER_CONNECT_FAILED, "获取工具列表失败: " + e.getMessage());
        }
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

    private String extractText(McpSchema.CallToolResult result) {
        if (result.content() == null) return null;
        return result.content().stream()
                .filter(McpSchema.TextContent.class::isInstance)
                .map(c -> ((McpSchema.TextContent) c).text())
                .collect(Collectors.joining("\n"));
    }
}
