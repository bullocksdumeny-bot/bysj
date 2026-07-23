package com.campusworkflow.audit.api;

import com.campusworkflow.audit.application.AuditService;
import com.campusworkflow.audit.domain.AuditRecord;
import com.campusworkflow.common.api.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/audit-records")
public class AuditController {
    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('audit:read')")
    public ApiResponse<List<AuditRecord>> recent(@RequestParam(defaultValue = "50") int limit) {
        return ApiResponse.success(auditService.recent(limit));
    }
}
