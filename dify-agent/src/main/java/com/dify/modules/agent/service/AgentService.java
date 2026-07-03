package com.dify.modules.agent.service;

import com.dify.common.web.PageResult;
import com.dify.modules.agent.dto.AgentCreateRequest;
import com.dify.modules.agent.dto.AgentDetailResponse;
import com.dify.modules.agent.dto.AgentListQuery;
import com.dify.modules.agent.dto.AgentListVo;
import com.dify.modules.agent.dto.AgentUpdateRequest;

import java.util.List;

public interface AgentService {

    AgentDetailResponse create(AgentCreateRequest request);

    AgentDetailResponse update(Long id, AgentUpdateRequest request);

    void delete(Long id);

    PageResult<AgentListVo> list(AgentListQuery query);

    AgentDetailResponse getDetail(Long id);

    AgentDetailResponse putTools(Long agentId, List<Long> toolIds);
}
