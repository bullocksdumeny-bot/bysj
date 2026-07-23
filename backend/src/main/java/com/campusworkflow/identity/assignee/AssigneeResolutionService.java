package com.campusworkflow.identity.assignee;

import com.campusworkflow.common.api.ErrorCode;
import com.campusworkflow.common.exception.BusinessException;
import org.springframework.stereotype.Service;

import java.util.List;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;

@Service
public class AssigneeResolutionService {
    private final List<AssigneeResolver> resolvers;
    private final AssigneePolicy assigneePolicy;
    private final CcRecipientPolicy ccRecipientPolicy;

    public AssigneeResolutionService(List<AssigneeResolver> resolvers, AssigneePolicy assigneePolicy,
                                     CcRecipientPolicy ccRecipientPolicy) {
        this.resolvers = resolvers;
        this.assigneePolicy = assigneePolicy;
        this.ccRecipientPolicy = ccRecipientPolicy;
    }

    public List<Long> resolve(AssigneeRule rule, AssigneeContext context) {
        return assigneePolicy.eligible(ProcessNodeType.APPROVAL, context.applicantUserId(),
                resolveCandidates(rule, context));
    }

    public List<Long> resolveTask(AssigneeRule rule, AssigneeContext context, ProcessNodeType nodeType) {
        return assigneePolicy.eligible(nodeType, context.applicantUserId(), resolveCandidates(rule, context));
    }

    public List<Long> resolveCc(AssigneeRule rule, AssigneeContext context) {
        return ccRecipientPolicy.recipients(context.applicantUserId(), resolveCandidates(rule, context));
    }

    private List<Long> resolveCandidates(AssigneeRule rule, AssigneeContext context) {
        AssigneeResolver resolver = resolvers.stream()
                .filter(candidate -> candidate.supports(rule.type()))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REQUEST, "Unsupported assignee rule"));
        return resolver.resolve(rule, context);
    }
}
