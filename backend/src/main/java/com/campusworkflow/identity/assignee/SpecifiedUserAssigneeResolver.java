package com.campusworkflow.identity.assignee;

import com.campusworkflow.identity.domain.User;
import com.campusworkflow.identity.infrastructure.UserMapper;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SpecifiedUserAssigneeResolver implements AssigneeResolver {
    private final UserMapper userMapper;

    public SpecifiedUserAssigneeResolver(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public boolean supports(AssigneeRuleType type) {
        return type == AssigneeRuleType.SPECIFIED_USER;
    }

    @Override
    public List<Long> resolve(AssigneeRule rule, AssigneeContext context) {
        Long userId = Long.valueOf(rule.value());
        User user = userMapper.selectById(userId);
        return user != null && Boolean.TRUE.equals(user.getEnabled()) ? List.of(userId) : List.of();
    }
}

