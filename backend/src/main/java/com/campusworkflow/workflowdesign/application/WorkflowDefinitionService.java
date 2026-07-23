package com.campusworkflow.workflowdesign.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusworkflow.audit.application.AuditService;
import com.campusworkflow.audit.domain.AuditAction;
import com.campusworkflow.audit.domain.AuditResult;
import com.campusworkflow.common.api.ErrorCode;
import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowdesign.api.WorkflowRequests;
import com.campusworkflow.workflowdesign.api.WorkflowViews;
import com.campusworkflow.workflowdesign.domain.WorkflowDefinition;
import com.campusworkflow.workflowdesign.domain.ProcessVersion;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.infrastructure.WorkflowDefinitionMapper;
import com.campusworkflow.workflowdesign.infrastructure.ProcessVersionMapper;
import com.campusworkflow.workflowdesign.validation.ProcessDslValidator;
import com.campusworkflow.workflowdesign.validation.ValidationReport;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.LocalDateTime;

@Service
public class WorkflowDefinitionService {
    private final WorkflowDefinitionMapper mapper;
    private final ProcessDslCodec codec;
    private final ProcessVersionMapper versionMapper;
    private final ProcessDslValidator validator;
    private final AuditService auditService;

    public WorkflowDefinitionService(WorkflowDefinitionMapper mapper, ProcessDslCodec codec,
                                     ProcessDslValidator validator, AuditService auditService,
                                     ProcessVersionMapper versionMapper) {
        this.mapper = mapper;
        this.codec = codec;
        this.validator = validator;
        this.auditService = auditService;
        this.versionMapper = versionMapper;
    }

    @Transactional(readOnly = true)
    public List<WorkflowViews.Definition> list() {
        return mapper.selectList(new LambdaQueryWrapper<WorkflowDefinition>()
                        .orderByDesc(WorkflowDefinition::getUpdatedAt))
                .stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public WorkflowViews.Definition get(Long id) {
        return view(required(id));
    }

    @Transactional
    public WorkflowViews.Definition create(WorkflowRequests.Create request, AuthenticatedUser actor,
                                           String auditDetail) {
        requireDslIdentity(request.code(), request.name(), request.dsl());
        WorkflowDefinition definition = new WorkflowDefinition();
        definition.setCode(request.code());
        definition.setName(request.name());
        definition.setDescription(request.description());
        definition.setFormVersionId(request.dsl().formVersionId());
        definition.setStatus("DRAFT");
        definition.setLifecycleStatus("DRAFT");
        definition.setDslJson(codec.write(request.dsl()));
        definition.setCreatedBy(actor.id());
        definition.setUpdatedBy(actor.id());
        definition.setVersion(0);
        try {
            mapper.insert(definition);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "Process code already exists");
        }
        auditService.recordCurrent(AuditAction.CREATE, "WORKFLOW_DEFINITION", definition.getId().toString(),
                AuditResult.SUCCESS, auditDetail + " " + definition.getCode());
        return view(definition);
    }

    @Transactional
    public WorkflowViews.Definition update(Long id, WorkflowRequests.Update request, AuthenticatedUser actor) {
        WorkflowDefinition definition = required(id);
        requireDraft(definition);
        requireDslIdentity(definition.getCode(), request.name(), request.dsl());
        definition.setName(request.name());
        definition.setDescription(request.description());
        definition.setFormVersionId(request.dsl().formVersionId());
        definition.setDslJson(codec.write(request.dsl()));
        definition.setUpdatedBy(actor.id());
        if (mapper.updateById(definition) != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "Process draft was modified concurrently");
        }
        auditService.recordCurrent(AuditAction.UPDATE, "WORKFLOW_DEFINITION", id.toString(),
                AuditResult.SUCCESS, "Updated process draft without runtime execution");
        return view(definition);
    }

    @Transactional
    public WorkflowViews.Definition copy(Long id, WorkflowRequests.Copy request, AuthenticatedUser actor) {
        WorkflowDefinition source = required(id);
        ProcessDsl sourceDsl = codec.read(source.getDslJson());
        ProcessDsl copiedDsl = new ProcessDsl(sourceDsl.dslVersion(), request.code(), request.name(),
                sourceDsl.formVersionId(), sourceDsl.nodes(), sourceDsl.safeEdges());
        return create(new WorkflowRequests.Create(request.code(), request.name(), request.description(), copiedDsl),
                actor, "Copied process draft");
    }

    @Transactional(readOnly = true)
    public WorkflowViews.Preview preview(ProcessDsl dsl) {
        return new WorkflowViews.Preview(dsl, validator.validate(dsl));
    }

    @Transactional(readOnly = true)
    public ValidationReport validate(Long id) {
        return validator.validate(codec.read(required(id).getDslJson()));
    }

    @Transactional
    public WorkflowViews.Definition publish(Long id, WorkflowRequests.Publish request, AuthenticatedUser actor) {
        WorkflowDefinition definition = required(id);
        if (definition.getCreatedBy() != null && !"PENDING_REVIEW".equals(effectiveLifecycle(definition))) {
            throw new BusinessException(ErrorCode.CONFLICT, "Only a pending review version can be published");
        }
        if (definition.getCreatedBy() != null && definition.getCreatedBy().equals(actor.id())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "A designer cannot review their own version");
        }
        ValidationReport report = validator.validate(codec.read(definition.getDslJson()));
        if (report.errorCount() > 0) {
            throw new BusinessException(ErrorCode.CONFLICT,
                    "Process has " + report.errorCount() + " validation error(s) and cannot be published");
        }
        if (report.warningCount() > 0 && !request.confirmWarnings()) {
            throw new BusinessException(ErrorCode.CONFLICT,
                    "Warnings must be explicitly confirmed before publication");
        }
        definition.setStatus("PUBLISHED");
        definition.setLifecycleStatus("PUBLISHED");
        definition.setPublishedBy(actor.id());
        definition.setPublishedAt(LocalDateTime.now());
        definition.setWarningsConfirmed(report.warningCount() > 0);
        definition.setUpdatedBy(actor.id());
        ProcessVersion version = new ProcessVersion();
        version.setProcessDefinitionId(definition.getId());
        version.setVersionNo(versionMapper.maxVersionNo(definition.getId()) + 1);
        version.setLifecycleStatus("PUBLISHED");
        version.setCreatedBy(definition.getCreatedBy());
        version.setTestedBy(definition.getTestedBy());
        version.setTestedAt(definition.getTestedAt());
        version.setTestComment(definition.getTestComment());
        version.setReviewedBy(actor.id());
        version.setReviewedAt(LocalDateTime.now());
        version.setReviewComment(request.reviewComment());
        version.setFormVersionId(definition.getFormVersionId());
        version.setDslJson(definition.getDslJson());
        version.setPublishedBy(actor.id());
        version.setPublishedAt(LocalDateTime.now());
        version.setWarningsConfirmed(report.warningCount() > 0);
        versionMapper.insert(version);
        definition.setActiveVersionId(version.getId());
        if (mapper.updateById(definition) != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "Process draft was modified concurrently");
        }
        auditService.recordCurrent(AuditAction.PUBLISH, "WORKFLOW_DEFINITION", id.toString(),
                AuditResult.SUCCESS, "Published deterministic process definition; warnings="
                        + report.warningCount() + ", confirmed=" + request.confirmWarnings());
        return view(definition);
    }

    @Transactional
    public WorkflowViews.Definition readyForTest(Long id, AuthenticatedUser actor) {
        WorkflowDefinition definition = required(id); requireLifecycle(definition, "DRAFT");
        ValidationReport report = validator.validate(codec.read(definition.getDslJson()));
        if (report.errorCount() > 0) throw new BusinessException(ErrorCode.CONFLICT, "Validation errors must be fixed before testing");
        definition.setLifecycleStatus("READY_FOR_TEST"); definition.setStatus("READY_FOR_TEST"); definition.setUpdatedBy(actor.id()); mapper.updateById(definition);
        return view(definition);
    }

    @Transactional
    public WorkflowViews.Definition testPassed(Long id, WorkflowRequests.TestResult request, AuthenticatedUser actor) {
        WorkflowDefinition definition = required(id); requireLifecycle(definition, "READY_FOR_TEST");
        definition.setLifecycleStatus("TEST_PASSED"); definition.setStatus("TEST_PASSED"); definition.setTestedBy(actor.id()); definition.setTestedAt(LocalDateTime.now()); definition.setTestComment(request.comment()); definition.setUpdatedBy(actor.id()); mapper.updateById(definition); return view(definition);
    }

    @Transactional
    public WorkflowViews.Definition submitReview(Long id, WorkflowRequests.Review request, AuthenticatedUser actor) {
        WorkflowDefinition definition = required(id); requireLifecycle(definition, "TEST_PASSED");
        definition.setLifecycleStatus("PENDING_REVIEW"); definition.setStatus("PENDING_REVIEW"); definition.setReviewComment(request.comment()); definition.setUpdatedBy(actor.id()); mapper.updateById(definition); return view(definition);
    }

    @Transactional
    public WorkflowViews.Definition disable(Long id, AuthenticatedUser actor) {
        WorkflowDefinition definition = required(id);
        if (!"PUBLISHED".equals(effectiveLifecycle(definition))) throw new BusinessException(ErrorCode.CONFLICT, "Only a published version can be disabled");
        definition.setLifecycleStatus("DISABLED"); definition.setStatus("DISABLED"); definition.setUpdatedBy(actor.id()); mapper.updateById(definition); return view(definition);
    }

    @Transactional
    public WorkflowViews.Definition createRevision(Long id, AuthenticatedUser actor) {
        WorkflowDefinition definition = required(id);
        if (!"PUBLISHED".equals(definition.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "Only a published definition can create a revision");
        }
        definition.setStatus("DRAFT");
        definition.setLifecycleStatus("DRAFT");
        definition.setUpdatedBy(actor.id());
        if (mapper.updateById(definition) != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "Process definition was modified concurrently");
        }
        auditService.recordCurrent(AuditAction.UPDATE, "WORKFLOW_DEFINITION", id.toString(),
                AuditResult.SUCCESS, "Created editable revision from immutable active process version");
        return view(definition);
    }

    @Transactional(readOnly = true)
    public ProcessDsl exportDsl(Long id) {
        return codec.read(required(id).getDslJson());
    }

    public WorkflowViews.Definition importDsl(WorkflowRequests.Create request, AuthenticatedUser actor) {
        return create(request, actor, "Imported process DSL");
    }

    private void requireDslIdentity(String code, String name, ProcessDsl dsl) {
        if (!code.equals(dsl.processKey())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "DSL processKey must match definition code");
        }
        if (!name.equals(dsl.name())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "DSL name must match definition name");
        }
    }

    private WorkflowDefinition required(Long id) {
        WorkflowDefinition definition = mapper.selectById(id);
        if (definition == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Process definition not found");
        }
        return definition;
    }

    private void requireDraft(WorkflowDefinition definition) {
        if (!"DRAFT".equals(definition.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "Published process definitions are immutable");
        }
    }

    private String effectiveLifecycle(WorkflowDefinition definition) {
        return definition.getLifecycleStatus() == null ? definition.getStatus() : definition.getLifecycleStatus();
    }

    private void requireLifecycle(WorkflowDefinition definition, String expected) {
        if (!expected.equals(effectiveLifecycle(definition))) throw new BusinessException(ErrorCode.CONFLICT, "Invalid version lifecycle state");
    }

    private WorkflowViews.Definition view(WorkflowDefinition definition) {
        return new WorkflowViews.Definition(definition.getId(), definition.getCode(), definition.getName(),
                definition.getDescription(), definition.getFormVersionId(), definition.getStatus(), effectiveLifecycle(definition),
                definition.getActiveVersionId(), codec.read(definition.getDslJson()), definition.getUpdatedAt(), definition.getVersion(),
                definition.getTestedBy(), definition.getTestedAt(), definition.getTestComment(), definition.getReviewComment());
    }
}
