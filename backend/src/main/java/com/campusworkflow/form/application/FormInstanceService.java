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
import com.campusworkflow.form.domain.FormInstance;
import com.campusworkflow.form.domain.FormInstanceRevision;
import com.campusworkflow.form.domain.FormSubmissionType;
import com.campusworkflow.form.domain.FormVersion;
import com.campusworkflow.form.infrastructure.FormDefinitionMapper;
import com.campusworkflow.form.infrastructure.FormInstanceMapper;
import com.campusworkflow.form.infrastructure.FormVersionMapper;
import com.campusworkflow.form.schema.FormFieldDefinition;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.form.validation.FormDataValidator;
import com.campusworkflow.form.validation.FormSubmissionValidationException;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.TextNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;

@Service
public class FormInstanceService {
    private final FormDefinitionMapper definitionMapper;
    private final FormVersionMapper versionMapper;
    private final FormInstanceMapper instanceMapper;
    private final FormSchemaCodec schemaCodec;
    private final FormDataValidator dataValidator;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;
    private final FormRevisionService revisionService;

    public FormInstanceService(FormDefinitionMapper definitionMapper, FormVersionMapper versionMapper,
                               FormInstanceMapper instanceMapper, FormSchemaCodec schemaCodec,
                               FormDataValidator dataValidator, ObjectMapper objectMapper,
                               AuditService auditService, FormRevisionService revisionService) {
        this.definitionMapper = definitionMapper;
        this.versionMapper = versionMapper;
        this.instanceMapper = instanceMapper;
        this.schemaCodec = schemaCodec;
        this.dataValidator = dataValidator;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
        this.revisionService = revisionService;
    }

    @Transactional
    public FormViews.InstanceView submit(Long formDefinitionId, FormRequests.Submission request,
                                         AuthenticatedUser applicant) {
        FormDefinition definition = definitionMapper.selectById(formDefinitionId);
        if (definition == null || !FormDefinitionStatus.PUBLISHED.name().equals(definition.getStatus())
                || definition.getActiveVersionId() == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Published form not found");
        }
        FormVersion version = versionMapper.selectById(definition.getActiveVersionId());
        FormSchema schema = schemaCodec.read(version.getSchemaJson());
        var validation = dataValidator.validate(schema, request.data(), applicant.id());
        if (!validation.valid()) {
            throw new FormSubmissionValidationException(validation.errors());
        }
        FormInstance instance = new FormInstance();
        instance.setFormDefinitionId(definition.getId());
        instance.setFormVersionId(version.getId());
        instance.setApplicantUserId(applicant.id());
        instance.setSubmittedAt(LocalDateTime.now());
        instanceMapper.insert(instance);
        FormInstanceRevision revision = revisionService.create(instance.getId(), version.getId(), 1,
                FormSubmissionType.INITIAL, null, writeData(validation.normalizedData()), applicant.id());
        instance.setCurrentRevisionId(revision.getId());
        instanceMapper.updateById(instance);
        auditService.recordCurrent(AuditAction.CREATE, "FORM_INSTANCE", instance.getId().toString(),
                AuditResult.SUCCESS, "Submitted form " + definition.getCode() + " without logging form data");
        return view(instance, version, schema, false);
    }

    @Transactional(readOnly = true)
    public List<FormViews.InstanceView> mine(AuthenticatedUser user) {
        return instanceMapper.selectList(new LambdaQueryWrapper<FormInstance>()
                        .eq(FormInstance::getApplicantUserId, user.id())
                        .orderByDesc(FormInstance::getSubmittedAt))
                .stream().map(instance -> {
                    FormVersion version = versionMapper.selectById(instance.getFormVersionId());
                    return view(instance, version, schemaCodec.read(version.getSchemaJson()), false);
                }).toList();
    }

    @Transactional(readOnly = true)
    public FormViews.InstanceView get(Long id, AuthenticatedUser user) {
        FormInstance instance = instanceMapper.selectById(id);
        if (instance == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Form instance not found");
        }
        boolean canReadAll = user.permissions().contains("form:instance:read");
        if (!instance.getApplicantUserId().equals(user.id()) && !canReadAll) {
            throw new BusinessException(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.message());
        }
        boolean sensitiveAllowed = user.permissions().contains("form:data:sensitive");
        FormVersion version = versionMapper.selectById(instance.getFormVersionId());
        FormSchema schema = schemaCodec.read(version.getSchemaJson());
        return view(instance, version, schema, sensitiveAllowed);
    }

    private FormViews.InstanceView view(FormInstance instance, FormVersion version, FormSchema schema,
                                        boolean sensitiveAllowed) {
        FormInstanceRevision revision = revisionService.required(instance.getCurrentRevisionId());
        Map<String, JsonNode> data = readData(revision.getDataJson());
        Map<String, JsonNode> safeData = new LinkedHashMap<>(data);
        for (FormFieldDefinition field : schema.fields()) {
            if (safeData.containsKey(field.stableKey())
                    && (field.masked() || (field.sensitive() && !sensitiveAllowed))) {
                safeData.put(field.stableKey(), TextNode.valueOf("******"));
            }
        }
        return new FormViews.InstanceView(instance.getId(), instance.getFormDefinitionId(),
                instance.getFormVersionId(), version.getVersionNo(), instance.getApplicantUserId(),
                instance.getSubmittedAt(), schema, Map.copyOf(safeData));
    }

    private String writeData(Map<String, JsonNode> data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize form data", exception);
        }
    }

    private Map<String, JsonNode> readData(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored form data is invalid", exception);
        }
    }
}
