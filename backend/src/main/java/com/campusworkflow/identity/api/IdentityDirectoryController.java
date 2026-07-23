package com.campusworkflow.identity.api;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusworkflow.common.api.ApiResponse;
import com.campusworkflow.identity.domain.Department;
import com.campusworkflow.identity.domain.User;
import com.campusworkflow.identity.infrastructure.DepartmentMapper;
import com.campusworkflow.identity.infrastructure.UserMapper;
import com.campusworkflow.identity.infrastructure.RoleMapper;
import com.campusworkflow.identity.domain.Role;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/directory")
public class IdentityDirectoryController {
    private final UserMapper userMapper;
    private final DepartmentMapper departmentMapper;
    private final RoleMapper roleMapper;

    public IdentityDirectoryController(UserMapper userMapper, DepartmentMapper departmentMapper,
                                       RoleMapper roleMapper) {
        this.userMapper = userMapper;
        this.departmentMapper = departmentMapper;
        this.roleMapper = roleMapper;
    }

    @GetMapping("/users")
    @PreAuthorize("hasAnyAuthority('form:submit', 'identity:user:read', 'workflow:design')")
    public ApiResponse<List<DirectoryItem>> users() {
        return ApiResponse.success(userMapper.selectList(new LambdaQueryWrapper<User>()
                        .eq(User::getEnabled, true).orderByAsc(User::getDisplayName))
                .stream().map(user -> new DirectoryItem(user.getId(), user.getDisplayName())).toList());
    }

    @GetMapping("/departments")
    @PreAuthorize("hasAnyAuthority('form:submit', 'identity:department:read', 'workflow:design')")
    public ApiResponse<List<DirectoryItem>> departments() {
        return ApiResponse.success(departmentMapper.selectList(new LambdaQueryWrapper<Department>()
                        .eq(Department::getEnabled, true).orderByAsc(Department::getName))
                .stream().map(department -> new DirectoryItem(department.getId(), department.getName())).toList());
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAnyAuthority('identity:role:read', 'workflow:design')")
    public ApiResponse<List<RoleDirectoryItem>> roles() {
        return ApiResponse.success(roleMapper.selectList(new LambdaQueryWrapper<Role>()
                        .eq(Role::getEnabled, true).orderByAsc(Role::getName))
                .stream().map(role -> new RoleDirectoryItem(role.getId(), role.getCode(), role.getName())).toList());
    }

    public record DirectoryItem(Long id, String name) {
    }

    public record RoleDirectoryItem(Long id, String code, String name) {
    }
}
