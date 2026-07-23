package com.campusworkflow.identity.assignee;

import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;

import java.util.List;

public interface AssigneePolicy {
    List<Long> eligible(ProcessNodeType nodeType, Long applicantUserId, List<Long> candidateUserIds);
}
