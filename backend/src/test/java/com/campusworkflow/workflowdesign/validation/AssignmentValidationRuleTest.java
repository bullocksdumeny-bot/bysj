package com.campusworkflow.workflowdesign.validation;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.campusworkflow.identity.assignee.AssigneeRuleType;
import com.campusworkflow.identity.domain.Department;
import com.campusworkflow.identity.domain.Role;
import com.campusworkflow.identity.domain.User;
import com.campusworkflow.identity.infrastructure.DepartmentMapper;
import com.campusworkflow.identity.infrastructure.RoleMapper;
import com.campusworkflow.identity.infrastructure.UserMapper;
import com.campusworkflow.workflowdesign.dsl.CanvasPosition;
import com.campusworkflow.workflowdesign.dsl.ProcessAssigneeRule;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AssignmentValidationRuleTest {
    private final UserMapper users = mock(UserMapper.class);
    private final RoleMapper roles = mock(RoleMapper.class);
    private final DepartmentMapper departments = mock(DepartmentMapper.class);
    private final AssignmentValidationRule rule = new AssignmentValidationRule(users, roles, departments);

    @Test
    void acceptsExistingUserRoleAndDepartmentLeaderBindings() {
        User user = user(true);
        Role role = new Role();
        role.setEnabled(true);
        Department department = new Department();
        department.setEnabled(true);
        department.setLeaderUserId(1L);
        when(users.selectById(1L)).thenReturn(user);
        when(roles.selectOne(any(Wrapper.class))).thenReturn(role);
        when(departments.selectList(any(Wrapper.class))).thenReturn(List.of(department));

        assertThat(validate(List.of(node("user", AssigneeRuleType.SPECIFIED_USER, "1"),
                node("role", AssigneeRuleType.SPECIFIED_ROLE, "COUNSELOR"),
                node("department", AssigneeRuleType.APPLICANT_DEPARTMENT_LEADER, null)))).isEmpty();
    }

    @Test
    void reportsMissingRuleAndUnavailableUserRoleDepartmentBindings() {
        when(departments.selectList(any(Wrapper.class))).thenReturn(List.of());
        List<ProcessNode> nodes = List.of(
                new ProcessNode("missing", ProcessNodeType.APPROVAL, "missing", new CanvasPosition(0, 0),
                        null, null, null),
                node("user", AssigneeRuleType.SPECIFIED_USER, "999"),
                node("role", AssigneeRuleType.SPECIFIED_ROLE, "UNKNOWN"),
                node("department", AssigneeRuleType.APPLICANT_DEPARTMENT_LEADER, null));
        assertThat(validate(nodes).stream().map(ValidationIssue::code)).contains(
                "ASSIGNEE_RULE_MISSING", "ASSIGNEE_USER_NOT_FOUND", "ASSIGNEE_ROLE_NOT_FOUND",
                "ASSIGNEE_DEPARTMENT_BINDING_NOT_FOUND");
    }

    private List<ValidationIssue> validate(List<ProcessNode> nodes) {
        ProcessDsl dsl = new ProcessDsl("1.0", "TEST_PROCESS", "Test", 1L, nodes, List.of());
        return rule.validate(new ProcessValidationContext(dsl, Map.of(), Set.of()));
    }

    private ProcessNode node(String id, AssigneeRuleType type, String value) {
        return new ProcessNode(id, ProcessNodeType.ACTION, id, new CanvasPosition(0, 0),
                new ProcessAssigneeRule(type, value), null, null);
    }

    private User user(boolean enabled) {
        User user = new User();
        user.setEnabled(enabled);
        return user;
    }
}
