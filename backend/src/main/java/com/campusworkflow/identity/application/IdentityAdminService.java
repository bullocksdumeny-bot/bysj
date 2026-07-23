package com.campusworkflow.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusworkflow.audit.application.AuditService;
import com.campusworkflow.audit.domain.AuditAction;
import com.campusworkflow.audit.domain.AuditResult;
import com.campusworkflow.common.api.ErrorCode;
import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.identity.api.IdentityRequests;
import com.campusworkflow.identity.api.IdentityViews;
import com.campusworkflow.identity.domain.Department;
import com.campusworkflow.identity.domain.Permission;
import com.campusworkflow.identity.domain.Role;
import com.campusworkflow.identity.domain.User;
import com.campusworkflow.identity.infrastructure.DepartmentMapper;
import com.campusworkflow.identity.infrastructure.IdentityRelationMapper;
import com.campusworkflow.identity.infrastructure.PermissionMapper;
import com.campusworkflow.identity.infrastructure.RoleMapper;
import com.campusworkflow.identity.infrastructure.UserMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class IdentityAdminService {
    private final UserMapper userMapper;
    private final DepartmentMapper departmentMapper;
    private final RoleMapper roleMapper;
    private final PermissionMapper permissionMapper;
    private final IdentityRelationMapper relationMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public IdentityAdminService(UserMapper userMapper, DepartmentMapper departmentMapper,
                                RoleMapper roleMapper, PermissionMapper permissionMapper,
                                IdentityRelationMapper relationMapper, PasswordEncoder passwordEncoder,
                                AuditService auditService) {
        this.userMapper = userMapper;
        this.departmentMapper = departmentMapper;
        this.roleMapper = roleMapper;
        this.permissionMapper = permissionMapper;
        this.relationMapper = relationMapper;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<IdentityViews.UserView> users() {
        return userMapper.selectList(new LambdaQueryWrapper<User>().orderByAsc(User::getId))
                .stream().map(this::userView).toList();
    }

    @Transactional
    public IdentityViews.UserView createUser(IdentityRequests.UserCreate request) {
        User user = new User();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName());
        user.setEmail(request.email());
        user.setEnabled(true);
        user.setVersion(0);
        try {
            userMapper.insert(user);
            replaceUserRelations(user.getId(), request.roleIds(), request.departmentIds());
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "Username or email already exists");
        }
        auditService.recordCurrent(AuditAction.CREATE, "USER", user.getId().toString(),
                AuditResult.SUCCESS, "Created user " + user.getUsername());
        return userView(user);
    }

    @Transactional
    public IdentityViews.UserView updateUser(Long id, IdentityRequests.UserUpdate request) {
        User user = requiredUser(id);
        user.setDisplayName(request.displayName());
        user.setEmail(request.email());
        user.setEnabled(request.enabled());
        if (request.newPassword() != null && !request.newPassword().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        }
        try {
            if (userMapper.updateById(user) != 1) {
                throw new BusinessException(ErrorCode.CONFLICT, "User was modified concurrently");
            }
            replaceUserRelations(id, request.roleIds(), request.departmentIds());
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "Email already exists");
        }
        auditService.recordCurrent(AuditAction.UPDATE, "USER", id.toString(),
                AuditResult.SUCCESS, "Updated user " + user.getUsername());
        return userView(user);
    }

    @Transactional(readOnly = true)
    public List<Department> departments() {
        return departmentMapper.selectList(new LambdaQueryWrapper<Department>().orderByAsc(Department::getId));
    }

    @Transactional
    public Department createDepartment(IdentityRequests.DepartmentUpsert request) {
        Department department = department(request);
        try {
            departmentMapper.insert(department);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "Department code already exists");
        }
        auditService.recordCurrent(AuditAction.CREATE, "DEPARTMENT", department.getId().toString(),
                AuditResult.SUCCESS, "Created department " + department.getCode());
        return department;
    }

    @Transactional
    public Department updateDepartment(Long id, IdentityRequests.DepartmentUpsert request) {
        Department department = departmentMapper.selectById(id);
        if (department == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Department not found");
        }
        department.setParentId(request.parentId());
        department.setCode(request.code());
        department.setName(request.name());
        department.setLeaderUserId(request.leaderUserId());
        department.setEnabled(request.enabled());
        if (departmentMapper.updateById(department) != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "Department was modified concurrently");
        }
        auditService.recordCurrent(AuditAction.UPDATE, "DEPARTMENT", id.toString(),
                AuditResult.SUCCESS, "Updated department " + department.getCode());
        return department;
    }

    @Transactional(readOnly = true)
    public List<IdentityViews.RoleView> roles() {
        return roleMapper.selectList(new LambdaQueryWrapper<Role>().orderByAsc(Role::getId))
                .stream().map(this::roleView).toList();
    }

    @Transactional(readOnly = true)
    public List<Permission> permissions() {
        return permissionMapper.selectList(new LambdaQueryWrapper<Permission>().orderByAsc(Permission::getCode));
    }

    @Transactional
    public IdentityViews.RoleView createRole(IdentityRequests.RoleCreate request) {
        Role role = new Role();
        role.setCode(request.code());
        role.setName(request.name());
        role.setDescription(request.description());
        role.setBuiltIn(false);
        role.setEnabled(true);
        try {
            roleMapper.insert(role);
            replaceRolePermissions(role.getId(), request.permissionIds());
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "Role code already exists");
        }
        auditService.recordCurrent(AuditAction.CREATE, "ROLE", role.getId().toString(),
                AuditResult.SUCCESS, "Created role " + role.getCode());
        return roleView(role);
    }

    @Transactional
    public IdentityViews.RoleView updateRole(Long id, IdentityRequests.RoleUpdate request) {
        Role role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Role not found");
        }
        role.setName(request.name());
        role.setDescription(request.description());
        role.setEnabled(request.enabled());
        roleMapper.updateById(role);
        replaceRolePermissions(id, request.permissionIds());
        auditService.recordCurrent(AuditAction.UPDATE, "ROLE", id.toString(),
                AuditResult.SUCCESS, "Updated role " + role.getCode());
        return roleView(role);
    }

    private User requiredUser(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "User not found");
        }
        return user;
    }

    private void replaceUserRelations(Long userId, List<Long> roleIds, List<Long> departmentIds) {
        relationMapper.deleteUserRoles(userId);
        safe(roleIds).forEach(roleId -> relationMapper.insertUserRole(userId, roleId));
        relationMapper.deleteUserDepartments(userId);
        List<Long> departments = safe(departmentIds);
        for (int index = 0; index < departments.size(); index++) {
            relationMapper.insertUserDepartment(userId, departments.get(index), index == 0);
        }
    }

    private void replaceRolePermissions(Long roleId, List<Long> permissionIds) {
        relationMapper.deleteRolePermissions(roleId);
        safe(permissionIds).forEach(permissionId -> relationMapper.insertRolePermission(roleId, permissionId));
    }

    private <T> List<T> safe(List<T> values) {
        return values == null ? List.of() : values.stream().distinct().toList();
    }

    private IdentityViews.UserView userView(User user) {
        return new IdentityViews.UserView(user.getId(), user.getUsername(), user.getDisplayName(),
                user.getEmail(), Boolean.TRUE.equals(user.getEnabled()),
                relationMapper.findRoleIds(user.getId()), relationMapper.findDepartmentIds(user.getId()));
    }

    private IdentityViews.RoleView roleView(Role role) {
        return new IdentityViews.RoleView(role.getId(), role.getCode(), role.getName(),
                role.getDescription(), Boolean.TRUE.equals(role.getBuiltIn()), Boolean.TRUE.equals(role.getEnabled()),
                relationMapper.findPermissionIds(role.getId()));
    }

    private Department department(IdentityRequests.DepartmentUpsert request) {
        Department department = new Department();
        department.setParentId(request.parentId());
        department.setCode(request.code());
        department.setName(request.name());
        department.setLeaderUserId(request.leaderUserId());
        department.setEnabled(request.enabled());
        department.setVersion(0);
        return department;
    }
}

