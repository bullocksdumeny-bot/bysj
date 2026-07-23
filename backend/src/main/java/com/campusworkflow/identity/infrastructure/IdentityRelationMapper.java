package com.campusworkflow.identity.infrastructure;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface IdentityRelationMapper {
    @Delete("DELETE FROM identity_user_role WHERE user_id = #{userId}")
    void deleteUserRoles(@Param("userId") Long userId);

    @Insert("INSERT INTO identity_user_role(user_id, role_id) VALUES(#{userId}, #{roleId})")
    void insertUserRole(@Param("userId") Long userId, @Param("roleId") Long roleId);

    @Delete("DELETE FROM identity_user_department WHERE user_id = #{userId}")
    void deleteUserDepartments(@Param("userId") Long userId);

    @Insert("""
            INSERT INTO identity_user_department(user_id, department_id, primary_department)
            VALUES(#{userId}, #{departmentId}, #{primaryDepartment})
            """)
    void insertUserDepartment(@Param("userId") Long userId, @Param("departmentId") Long departmentId,
                              @Param("primaryDepartment") boolean primaryDepartment);

    @Delete("DELETE FROM identity_role_permission WHERE role_id = #{roleId}")
    void deleteRolePermissions(@Param("roleId") Long roleId);

    @Insert("INSERT INTO identity_role_permission(role_id, permission_id) VALUES(#{roleId}, #{permissionId})")
    void insertRolePermission(@Param("roleId") Long roleId, @Param("permissionId") Long permissionId);

    @Select("SELECT role_id FROM identity_user_role WHERE user_id = #{userId} ORDER BY role_id")
    List<Long> findRoleIds(@Param("userId") Long userId);

    @Select("SELECT department_id FROM identity_user_department WHERE user_id = #{userId} ORDER BY primary_department DESC, department_id")
    List<Long> findDepartmentIds(@Param("userId") Long userId);

    @Select("SELECT permission_id FROM identity_role_permission WHERE role_id = #{roleId} ORDER BY permission_id")
    List<Long> findPermissionIds(@Param("roleId") Long roleId);
}

