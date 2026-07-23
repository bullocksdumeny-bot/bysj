package com.campusworkflow.identity.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.identity.domain.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    @Select("""
            SELECT DISTINCT p.code
            FROM identity_permission p
            JOIN identity_role_permission rp ON rp.permission_id = p.id
            JOIN identity_user_role ur ON ur.role_id = rp.role_id
            JOIN identity_role r ON r.id = ur.role_id
            WHERE ur.user_id = #{userId} AND r.enabled = TRUE
            """)
    List<String> findPermissionCodes(@Param("userId") Long userId);

    @Select("""
            SELECT r.code FROM identity_role r
            JOIN identity_user_role ur ON ur.role_id = r.id
            WHERE ur.user_id = #{userId} AND r.enabled = TRUE
            """)
    List<String> findRoleCodes(@Param("userId") Long userId);

    @Select("""
            SELECT DISTINCT u.* FROM identity_user u
            JOIN identity_user_role ur ON ur.user_id = u.id
            JOIN identity_role r ON r.id = ur.role_id
            WHERE r.code = #{roleCode} AND u.enabled = TRUE AND r.enabled = TRUE
            ORDER BY u.id
            """)
    List<User> findEnabledByRoleCode(@Param("roleCode") String roleCode);
}

