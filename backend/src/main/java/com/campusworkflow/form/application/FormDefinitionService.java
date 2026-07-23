package com.campusworkflow.form.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusworkflow.audit.application.AuditService;
import com.campusworkflow.audit.domain.AuditAction;
import com.campusworkflow.audit.domain.AuditResult;
import com.campusworkflow.common.api.ErrorCode;
import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.form.api.FormRequests;
import com.campusworkflow.form.api.FormViews;
import com.campusworkflow.form.domain.FormDefinition;
import com.campusworkflow.form.domain.FormDefinitionStatus;
import com.campusworkflow.form.domain.FormVersion;
import com.campusworkflow.form.domain.FormVersionStatus;
import com.campusworkflow.form.infrastructure.FormDefinitionMapper;
import com.campusworkflow.form.infrastructure.FormVersionMapper;
import com.campusworkflow.form.reference.FieldReference;
import com.campusworkflow.form.reference.FormFieldReferenceQuery;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.form.validation.FormSchemaValidator;
import com.campusworkflow.identity.security.AuthenticatedUser;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class FormDefinitionService {
    private final FormDefinitionMapper definitionMapper;
    private final FormVersionMapper versionMapper;
    private final FormSchemaCodec schemaCodec;
    private final FormSchemaValidator schemaValidator;
    private final FormFieldReferenceQuery referenceQuery;
    private final AuditService auditService;

    public FormDefinitionService(FormDefinitionMapper definitionMapper, FormVersionMapper versionMapper,
                                 FormSchemaCodec schemaCodec, FormSchemaValidator schemaValidator,
                                 FormFieldReferenceQuery referenceQuery, AuditService auditService) {
        this.definitionMapper = definitionMapper;
        this.versionMapper = versionMapper;
        this.schemaCodec = schemaCodec;
        this.schemaValidator = schemaValidator;
        this.referenceQuery = referenceQuery;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<FormViews.DefinitionView> list() {
        return definitionMapper.selectList(new LambdaQueryWrapper<FormDefinition>()
                        .orderByDesc(FormDefinition::getUpdatedAt))
                .stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public FormViews.DefinitionView get(Long id) {
        return view(requiredDefinition(id));
    }

    @Transactional
    public FormViews.DefinitionView create(FormRequests.CreateDefinition request, AuthenticatedUser actor) {
        schemaValidator.validate(request.schema());
        FormDefinition definition = new FormDefinition();
        definition.setCode(request.code());
        definition.setName(request.name());
        definition.setDescription(request.description());
        if (definition.getActiveVersionId() == null) {
            definition.setStatus(FormDefinitionStatus.DRAFT.name());
        }
        definition.setCreatedBy(actor.id());
        definition.setVersion(0);
        try {
            definitionMapper.insert(definition);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "Form code already exists");
        }
        FormVersion version = newVersion(definition.getId(), 1, request.schema(), actor.id());
        versionMapper.insert(version);
        auditService.recordCurrent(AuditAction.CREATE, "FORM_DEFINITION", definition.getId().toString(),
                AuditResult.SUCCESS, "Created form definition " + definition.getCode());
        return view(definition);
    }

    @Transactional
    public FormViews.DefinitionView updateDraft(Long id, FormRequests.UpdateDraft request,
                                                AuthenticatedUser actor) {
        schemaValidator.validate(request.schema());
        FormDefinition definition = requiredDefinition(id);
        FormVersion draft = latestDraft(id);
        if (draft == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "Published versions are immutable; create a revision");
        }
        checkRemovedReferences(id, schemaCodec.read(draft.getSchemaJson()), request.schema());
        definition.setName(request.name());
        definition.setDescription(request.description());
        if (FormDefinitionStatus.DISABLED.name().equals(definition.getStatus())) {
            definition.setStatus(FormDefinitionStatus.DRAFT.name());
        }
        if (definitionMapper.updateById(definition) != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "Form definition was modified concurrently");
        }
        draft.setSchemaJson(schemaCodec.write(request.schema()));
        versionMapper.updateById(draft);
        auditService.recordCurrent(AuditAction.UPDATE, "FORM_VERSION", draft.getId().toString(),
                AuditResult.SUCCESS, "Updated form draft version " + draft.getVersionNo());
        return view(definition);
    }

    @Transactional
    public FormViews.DefinitionView createRevision(Long id, AuthenticatedUser actor) {
        FormDefinition definition = requiredDefinition(id);
        if (latestDraft(id) != null) {
            throw new BusinessException(ErrorCode.CONFLICT, "An editable draft already exists");
        }
        FormVersion source = definition.getActiveVersionId() == null
                ? latestVersion(id) : versionMapper.selectById(definition.getActiveVersionId());
        if (source == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "No source version exists");
        }
        int next = latestVersion(id).getVersionNo() + 1;
        FormVersion revision = newVersion(id, next, schemaCodec.read(source.getSchemaJson()), actor.id());
        versionMapper.insert(revision);
        if (definition.getActiveVersionId() == null
                || FormDefinitionStatus.DISABLED.name().equals(definition.getStatus())) {
            definition.setStatus(FormDefinitionStatus.DRAFT.name());
        }
        definitionMapper.updateById(definition);
        auditService.recordCurrent(AuditAction.CREATE, "FORM_VERSION", revision.getId().toString(),
                AuditResult.SUCCESS, "Created revision " + next);
        return view(definition);
    }

    @Transactional
    public FormViews.DefinitionView publish(Long id, AuthenticatedUser actor) {
        FormDefinition definition = requiredDefinition(id);
        FormVersion draft = latestDraft(id);
        if (draft == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "No draft version to publish");
        }
        schemaValidator.validate(schemaCodec.read(draft.getSchemaJson()));
        draft.setStatus(FormVersionStatus.PUBLISHED.name());
        draft.setPublishedBy(actor.id());
        draft.setPublishedAt(LocalDateTime.now());
        versionMapper.updateById(draft);
        definition.setActiveVersionId(draft.getId());
        definition.setStatus(FormDefinitionStatus.PUBLISHED.name());
        definitionMapper.updateById(definition);
        auditService.recordCurrent(AuditAction.PUBLISH, "FORM_VERSION", draft.getId().toString(),
                AuditResult.SUCCESS, "Published form version " + draft.getVersionNo());
        return view(definition);
    }

    @Transactional
    public FormViews.DefinitionView disable(Long id) {
        FormDefinition definition = requiredDefinition(id);
        definition.setStatus(FormDefinitionStatus.DISABLED.name());
        definitionMapper.updateById(definition);
        auditService.recordCurrent(AuditAction.UPDATE, "FORM_DEFINITION", id.toString(),
                AuditResult.SUCCESS, "Disabled form definition");
        return view(definition);
    }

    @Transactional(readOnly = true)
    public List<FieldReference> references(Long id, String stableKey) {
        requiredDefinition(id);
        return referenceQuery.findReferences(id, stableKey);
    }

    @Transactional(readOnly = true)
    public List<FormViews.PublishedFormView> publishedForms() {
        return definitionMapper.selectList(new LambdaQueryWrapper<FormDefinition>()
                        .eq(FormDefinition::getStatus, FormDefinitionStatus.PUBLISHED.name())
                        .isNotNull(FormDefinition::getActiveVersionId)
                        .orderByAsc(FormDefinition::getName))
                .stream().map(this::publishedView).toList();
    }

    @Transactional(readOnly = true)
    public FormViews.PublishedFormView publishedForm(Long id) {
        FormDefinition definition = requiredDefinition(id);
        if (!FormDefinitionStatus.PUBLISHED.name().equals(definition.getStatus())
                || definition.getActiveVersionId() == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Published form not found");
        }
        return publishedView(definition);
    }

    FormDefinition requiredDefinition(Long id) {
        FormDefinition definition = definitionMapper.selectById(id);
        if (definition == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Form definition not found");
        }
        return definition;
    }

    FormVersion requiredVersion(Long id) {
        FormVersion version = versionMapper.selectById(id);
        if (version == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Form version not found");
        }
        return version;
    }

    private FormViews.PublishedFormView publishedView(FormDefinition definition) {
        FormVersion version = requiredVersion(definition.getActiveVersionId());
        return new FormViews.PublishedFormView(definition.getId(), definition.getCode(), definition.getName(),
                definition.getDescription(), version.getId(), version.getVersionNo(),
                schemaCodec.read(version.getSchemaJson()));
    }

    private FormViews.DefinitionView view(FormDefinition definition) {
        List<FormViews.VersionView> versions = versions(definition.getId()).stream()
                .map(version -> new FormViews.VersionView(version.getId(), version.getVersionNo(),
                        version.getStatus(), schemaCodec.read(version.getSchemaJson()),
                        version.getCreatedAt(), version.getPublishedAt()))
                .toList();
        return new FormViews.DefinitionView(definition.getId(), definition.getCode(), definition.getName(),
                definition.getDescription(), definition.getStatus(), definition.getActiveVersionId(), versions);
    }

    private List<FormVersion> versions(Long definitionId) {
        return versionMapper.selectList(new LambdaQueryWrapper<FormVersion>()
                .eq(FormVersion::getFormDefinitionId, definitionId)
                .orderByDesc(FormVersion::getVersionNo));
    }

    private FormVersion latestDraft(Long definitionId) {
        return versionMapper.selectOne(new LambdaQueryWrapper<FormVersion>()
                .eq(FormVersion::getFormDefinitionId, definitionId)
                .eq(FormVersion::getStatus, FormVersionStatus.DRAFT.name())
                .orderByDesc(FormVersion::getVersionNo)
                .last("LIMIT 1"));
    }

    private FormVersion latestVersion(Long definitionId) {
        return versionMapper.selectOne(new LambdaQueryWrapper<FormVersion>()
                .eq(FormVersion::getFormDefinitionId, definitionId)
                .orderByDesc(FormVersion::getVersionNo)
                .last("LIMIT 1"));
    }

    private FormVersion newVersion(Long definitionId, int versionNo, FormSchema schema, Long actorId) {
        FormVersion version = new FormVersion();
        version.setFormDefinitionId(definitionId);
        version.setVersionNo(versionNo);
        version.setStatus(FormVersionStatus.DRAFT.name());
        version.setSchemaJson(schemaCodec.write(schema));
        version.setCreatedBy(actorId);
        return version;
    }

    private void checkRemovedReferences(Long definitionId, FormSchema previous, FormSchema next) {
        Set<String> nextKeys = new HashSet<>();
        next.fields().forEach(field -> nextKeys.add(field.stableKey()));
        previous.fields().stream()
                .map(field -> field.stableKey())
                .filter(key -> !nextKeys.contains(key))
                .forEach(key -> {
                    List<FieldReference> references = referenceQuery.findReferences(definitionId, key);
                    if (!references.isEmpty()) {
                        throw new BusinessException(ErrorCode.CONFLICT,
                                "Field " + key + " is referenced and cannot be removed or renamed");
                    }
                });
    }
}
