package com.campusworkflow.identity.assignee;

import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RejectApplicantTaskPolicy implements AssigneePolicy {
    @Override
    public List<Long> eligible(ProcessNodeType nodeType, Long applicantUserId, List<Long> candidates) {
        if (nodeType != ProcessNodeType.APPROVAL && nodeType != ProcessNodeType.ACTION) {
            return candidates.stream().distinct().sorted().toList();
        }
        return candidates.stream().filter(candidate -> !candidate.equals(applicantUserId))
                .distinct().sorted().toList();
    }
}
