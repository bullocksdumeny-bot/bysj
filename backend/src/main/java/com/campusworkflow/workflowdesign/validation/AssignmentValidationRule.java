package com.campusworkflow.workflowdesign.validation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusworkflow.identity.assignee.AssigneeRuleType;
import com.campusworkflow.identity.domain.Department;
import com.campusworkflow.identity.domain.Role;
import com.campusworkflow.identity.domain.User;
import com.campusworkflow.identity.infrastructure.DepartmentMapper;
import com.campusworkflow.identity.infrastructure.RoleMapper;
import com.campusworkflow.identity.infrastructure.UserMapper;
import com.campusworkflow.workflowdesign.dsl.ProcessAssigneeRule;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Order(20)
public class AssignmentValidationRule implements ProcessValidationRule {
    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final DepartmentMapper departmentMapper;

    public AssignmentValidationRule(UserMapper userMapper, RoleMapper roleMapper, DepartmentMapper departmentMapper) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.departmentMapper = departmentMapper;
    }

    @Override
    public List<ValidationIssue> validate(ProcessValidationContext context) {
        List<ValidationIssue> issues = new ArrayList<>();
        for (ProcessNode node : context.dsl().nodes()) {
            boolean required = node.type() == ProcessNodeType.APPROVAL || node.type() == ProcessNodeType.ACTION;
            if (required && node.assigneeRule() == null) {
                issues.add(error("ASSIGNEE_RULE_MISSING", node.id(), "审批或人工办理节点没有办理人规则。",
                        "配置指定用户、指定角色或申请人所在部门负责人。"));
                continue;
            }
            if (node.assigneeRule() == null) continue;
            validateBinding(node, node.assigneeRule(), issues);
        }
        return issues;
    }

    private void validateBinding(ProcessNode node, ProcessAssigneeRule rule, List<ValidationIssue> issues) {
        if (rule.type() == AssigneeRuleType.SPECIFIED_USER) {
            User user = numeric(rule.value()) ? userMapper.selectById(Long.valueOf(rule.value())) : null;
            if (user == null || !Boolean.TRUE.equals(user.getEnabled())) {
                issues.add(error("ASSIGNEE_USER_NOT_FOUND", node.id(), "办理人绑定的用户不存在或已停用。",
                        "重新选择一个启用用户。"));
            }
        } else if (rule.type() == AssigneeRuleType.SPECIFIED_ROLE) {
            Role role = roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                    .eq(Role::getCode, rule.value()).eq(Role::getEnabled, true));
            if (role == null) {
                issues.add(error("ASSIGNEE_ROLE_NOT_FOUND", node.id(), "办理人绑定的角色不存在或已停用。",
                        "重新选择一个启用角色。"));
            }
        } else if (rule.type() == AssigneeRuleType.APPLICANT_DEPARTMENT_LEADER) {
            long usableDepartments = departmentMapper.selectList(new LambdaQueryWrapper<Department>()
                            .eq(Department::getEnabled, true))
                    .stream().filter(department -> department.getLeaderUserId() != null)
                    .filter(department -> {
                        User leader = userMapper.selectById(department.getLeaderUserId());
                        return leader != null && Boolean.TRUE.equals(leader.getEnabled());
                    }).count();
            if (usableDepartments == 0) {
                issues.add(error("ASSIGNEE_DEPARTMENT_BINDING_NOT_FOUND", node.id(),
                        "没有可解析负责人的启用部门。", "为至少一个启用部门绑定启用的负责人。"));
            }
        }
    }

    private boolean numeric(String value) {
        if (value == null || value.isBlank()) return false;
        try { Long.parseLong(value); return true; }
        catch (NumberFormatException exception) { return false; }
    }

    private ValidationIssue error(String code, String id, String message, String suggestion) {
        return new ValidationIssue(code, ValidationSeverity.ERROR, ValidationObjectType.ASSIGNEE, id,
                message, suggestion);
    }
}
