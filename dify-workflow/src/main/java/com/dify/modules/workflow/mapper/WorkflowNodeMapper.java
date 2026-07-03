package com.dify.modules.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dify.modules.workflow.entity.WorkflowNodePo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface WorkflowNodeMapper extends BaseMapper<WorkflowNodePo> {

    List<WorkflowNodePo> selectByWorkflowId(@Param("workflowId") Long workflowId);
}
