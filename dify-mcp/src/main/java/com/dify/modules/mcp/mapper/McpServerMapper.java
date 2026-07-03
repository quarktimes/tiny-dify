package com.dify.modules.mcp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dify.modules.mcp.entity.McpServerPo;
import org.apache.ibatis.annotations.Select;

public interface McpServerMapper extends BaseMapper<McpServerPo> {

    @Select("SELECT COUNT(*) FROM agent_tool b INNER JOIN t_mcp_tool t ON b.tool_id = t.id WHERE t.mcp_server_id = #{mcpServerId}")
    int countAgentToolsByMcpServerId(Long mcpServerId);
}
