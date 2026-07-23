package com.campusworkflow.workflowruntime.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.workflowruntime.domain.TransitionHistory;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TransitionHistoryMapper extends BaseMapper<TransitionHistory> {
}
