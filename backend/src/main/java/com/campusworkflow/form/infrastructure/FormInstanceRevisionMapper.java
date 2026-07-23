package com.campusworkflow.form.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.form.domain.FormInstanceRevision;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface FormInstanceRevisionMapper extends BaseMapper<FormInstanceRevision> {
    @Select("""
            SELECT * FROM form_instance_revision
            WHERE form_instance_id = #{formInstanceId}
            ORDER BY revision_number
            """)
    List<FormInstanceRevision> findByInstanceId(@Param("formInstanceId") Long formInstanceId);
}
