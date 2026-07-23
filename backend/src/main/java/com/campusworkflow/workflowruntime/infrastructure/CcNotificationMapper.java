package com.campusworkflow.workflowruntime.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.workflowruntime.domain.CcNotification;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CcNotificationMapper extends BaseMapper<CcNotification> {
}
