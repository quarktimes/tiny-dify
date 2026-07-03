package com.dify.modules.mcp.service;

import com.dify.common.web.PageResult;
import com.dify.modules.mcp.dto.*;

import java.util.Collection;
import java.util.List;

public interface McpServerService {

    McpServerDetailVo create(McpServerCreateRequest request);

    McpServerDetailVo update(Long id, McpServerUpdateRequest request);

    void delete(Long id);

    McpServerDetailVo getDetail(Long id);

    PageResult<McpServerListVo> list(int page, int size, String name, Boolean enabled);

    /**
     * 测试连通性。成功时将工具列表同步到 t_mcp_tool 表。
     *
     * @return 成功时返回工具数量描述，失败抛 BizException
     */
    String testConnection(Long id);

    /**
     * 校验工具 ID 列表是否合法：每个工具必须存在且所属 MCP Server 已启用。
     *
     * @param toolIds 工具 ID 列表（不超过 10 个）
     * @throws BizException 工具不存在或 Server 已禁用时抛出
     */
    void validateToolBindings(List<Long> toolIds);

    /**
     * 查询所有已启用 MCP Server 下的工具列表（供 Agent 工具绑定界面使用）。
     */
    List<McpToolVo> listAllEnabledTools();

    /**
     * 批量查询工具详情（供 Agent 详情展示绑定工具用）。
     */
    List<McpToolVo> listToolsByIds(Collection<Long> toolIds);
}
