package com.campusworkflow.identity.assignee;

import com.campusworkflow.identity.domain.Department;
import com.campusworkflow.identity.domain.User;
import com.campusworkflow.identity.infrastructure.DepartmentMapper;
import com.campusworkflow.identity.infrastructure.UserMapper;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ApplicantDepartmentLeaderAssigneeResolver implements AssigneeResolver {
    private final DepartmentMapper departmentMapper;
    private final UserMapper userMapper;

    public ApplicantDepartmentLeaderAssigneeResolver(DepartmentMapper departmentMapper, UserMapper userMapper) {
        this.departmentMapper = departmentMapper;
        this.userMapper = userMapper;
    }

    @Override
    public boolean supports(AssigneeRuleType type) {
        return type == AssigneeRuleType.APPLICANT_DEPARTMENT_LEADER;
    }

    @Override
    public List<Long> resolve(AssigneeRule rule, AssigneeContext context) {
        Department department = departmentMapper.findPrimaryForUser(context.applicantUserId());
        if (department == null || department.getLeaderUserId() == null || !Boolean.TRUE.equals(department.getEnabled())) {
            return List.of();
        }
        User leader = userMapper.selectById(department.getLeaderUserId());
        return leader != null && Boolean.TRUE.equals(leader.getEnabled()) ? List.of(leader.getId()) : List.of();
    }
}

