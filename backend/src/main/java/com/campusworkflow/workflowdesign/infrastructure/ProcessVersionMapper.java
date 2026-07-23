package com.campusworkflow.workflowdesign.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.workflowdesign.domain.ProcessVersion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ProcessVersionMapper extends BaseMapper<ProcessVersion> {
    @Select("SELECT COALESCE(MAX(version_no), 0) FROM process_version WHERE process_definition_id = #{definitionId}")
    int maxVersionNo(Long definitionId);
}
