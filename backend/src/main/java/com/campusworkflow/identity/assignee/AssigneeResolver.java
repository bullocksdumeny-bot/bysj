package com.campusworkflow.identity.assignee;

import java.util.List;

public interface AssigneeResolver {
    boolean supports(AssigneeRuleType type);

    List<Long> resolve(AssigneeRule rule, AssigneeContext context);
}

