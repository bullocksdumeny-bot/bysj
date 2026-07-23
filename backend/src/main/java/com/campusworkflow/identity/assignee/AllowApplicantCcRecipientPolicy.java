package com.campusworkflow.identity.assignee;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AllowApplicantCcRecipientPolicy implements CcRecipientPolicy {
    @Override
    public List<Long> recipients(Long applicantUserId, List<Long> candidates) {
        return candidates.stream().distinct().sorted().toList();
    }
}
