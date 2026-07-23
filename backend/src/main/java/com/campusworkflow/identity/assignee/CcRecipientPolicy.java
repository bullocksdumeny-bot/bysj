package com.campusworkflow.identity.assignee;

import java.util.List;

public interface CcRecipientPolicy {
    List<Long> recipients(Long applicantUserId, List<Long> candidateUserIds);
}
