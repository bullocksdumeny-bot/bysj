package com.campusworkflow.audit.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusworkflow.audit.domain.AuditAction;
import com.campusworkflow.audit.domain.AuditRecord;
import com.campusworkflow.audit.domain.AuditResult;
import com.campusworkflow.audit.infrastructure.AuditRecordMapper;
import com.campusworkflow.identity.security.AuthenticatedUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuditService {
    private final AuditRecordMapper mapper;

    public AuditService(AuditRecordMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long actorId, String actorUsername, AuditAction action, String objectType,
                       String objectId, AuditResult result, String detail, String ipAddress) {
        AuditRecord record = new AuditRecord();
        record.setActorUserId(actorId);
        record.setActorUsername(actorUsername);
        record.setAction(action.name());
        record.setObjectType(objectType);
        record.setObjectId(objectId);
        record.setResult(result.name());
        record.setDetail(truncate(detail));
        record.setIpAddress(ipAddress);
        record.setOccurredAt(LocalDateTime.now());
        mapper.insert(record);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordCurrent(AuditAction action, String objectType, String objectId,
                              AuditResult result, String detail) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            record(user.id(), user.getUsername(), action, objectType, objectId, result, detail, null);
        } else {
            record(null, authentication == null ? null : authentication.getName(),
                    action, objectType, objectId, result, detail, null);
        }
    }

    @Transactional(readOnly = true)
    public List<AuditRecord> recent(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return mapper.selectList(new LambdaQueryWrapper<AuditRecord>()
                .orderByDesc(AuditRecord::getOccurredAt)
                .last("LIMIT " + safeLimit));
    }

    private String truncate(String detail) {
        if (detail == null || detail.length() <= 1000) {
            return detail;
        }
        return detail.substring(0, 1000);
    }
}
