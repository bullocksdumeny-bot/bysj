package com.campusworkflow.identity.assignee;

import com.campusworkflow.identity.infrastructure.UserMapper;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SpecifiedRoleAssigneeResolver implements AssigneeResolver {
    private final UserMapper userMapper;

    public SpecifiedRoleAssigneeResolver(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public boolean supports(AssigneeRuleType type) {
        return type == AssigneeRuleType.SPECIFIED_ROLE;
    }

    @Override
    public List<Long> resolve(AssigneeRule rule, AssigneeContext context) {
        return userMapper.findEnabledByRoleCode(rule.value()).stream().map(user -> user.getId()).distinct().toList();
    }
}

