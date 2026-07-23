package com.campusworkflow.identity.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.identity.domain.Department;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DepartmentMapper extends BaseMapper<Department> {
    @Select("""
            SELECT d.* FROM identity_department d
            JOIN identity_user_department ud ON ud.department_id = d.id
            WHERE ud.user_id = #{userId}
            ORDER BY ud.primary_department DESC, d.id
            LIMIT 1
            """)
    Department findPrimaryForUser(@Param("userId") Long userId);
}

