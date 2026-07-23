package com.campusworkflow.identity.assignee;

import com.campusworkflow.identity.domain.Department;
import com.campusworkflow.identity.domain.User;
import com.campusworkflow.identity.infrastructure.DepartmentMapper;
import com.campusworkflow.identity.infrastructure.UserMapper;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ApplicantDepartmentLeaderAssigneeResolverTest {
    @Test
    void resolvesEnabledLeaderOfApplicantsPrimaryDepartment() {
        DepartmentMapper departmentMapper = mock(DepartmentMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        Department department = new Department();
        department.setEnabled(true);
        department.setLeaderUserId(9L);
        User leader = new User();
        leader.setId(9L);
        leader.setEnabled(true);
        when(departmentMapper.findPrimaryForUser(3L)).thenReturn(department);
        when(userMapper.selectById(9L)).thenReturn(leader);
        var resolver = new ApplicantDepartmentLeaderAssigneeResolver(departmentMapper, userMapper);

        List<Long> result = resolver.resolve(
                new AssigneeRule(AssigneeRuleType.APPLICANT_DEPARTMENT_LEADER, null),
                new AssigneeContext(3L));

        assertThat(result).containsExactly(9L);
    }

    @Test
    void assigneePolicyRemovesApplicantFromApprovalAndAction() {
        var policy = new RejectApplicantTaskPolicy();
        assertThat(policy.eligible(ProcessNodeType.APPROVAL, 3L, List.of(3L, 9L, 9L)))
                .containsExactly(9L);
        assertThat(policy.eligible(ProcessNodeType.ACTION, 3L, List.of(3L, 9L, 9L)))
                .containsExactly(9L);
    }
}
