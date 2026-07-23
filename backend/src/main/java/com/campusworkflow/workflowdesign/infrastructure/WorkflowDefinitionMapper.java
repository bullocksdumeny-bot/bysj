package com.campusworkflow.workflowdesign.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.workflowdesign.domain.WorkflowDefinition;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface WorkflowDefinitionMapper extends BaseMapper<WorkflowDefinition> {
    @Select("""
            SELECT w.* FROM workflow_definition w
            JOIN form_version fv ON fv.id = w.form_version_id
            WHERE fv.form_definition_id = #{formDefinitionId}
            """)
    List<WorkflowDefinition> findByFormDefinitionId(@Param("formDefinitionId") Long formDefinitionId);
}
