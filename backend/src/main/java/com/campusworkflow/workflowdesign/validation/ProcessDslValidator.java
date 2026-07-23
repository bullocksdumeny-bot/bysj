package com.campusworkflow.workflowdesign.validation;

import com.campusworkflow.form.application.FormSchemaCodec;
import com.campusworkflow.form.domain.FormDefinition;
import com.campusworkflow.form.domain.FormVersion;
import com.campusworkflow.form.domain.FormVersionStatus;
import com.campusworkflow.form.infrastructure.FormDefinitionMapper;
import com.campusworkflow.form.infrastructure.FormVersionMapper;
import com.campusworkflow.form.schema.FormFieldDefinition;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class ProcessDslValidator {
    private final FormVersionMapper formVersionMapper;
    private final FormDefinitionMapper formDefinitionMapper;
    private final FormSchemaCodec formSchemaCodec;
    private final List<ProcessValidationRule> rules;

    public ProcessDslValidator(FormVersionMapper formVersionMapper, FormDefinitionMapper formDefinitionMapper,
                               FormSchemaCodec formSchemaCodec, List<ProcessValidationRule> rules) {
        this.formVersionMapper = formVersionMapper;
        this.formDefinitionMapper = formDefinitionMapper;
        this.formSchemaCodec = formSchemaCodec;
        this.rules = List.copyOf(rules);
    }

    public ValidationReport validate(ProcessDsl dsl) {
        List<ValidationIssue> issues = new ArrayList<>();
        Map<String, FormFieldDefinition> fields = new HashMap<>();
        Set<String> deprecated = new HashSet<>();
        FormVersion formVersion = formVersionMapper.selectById(dsl.formVersionId());
        if (formVersion == null || !FormVersionStatus.PUBLISHED.name().equals(formVersion.getStatus())) {
            issues.add(new ValidationIssue("FORM_VERSION_UNAVAILABLE", ValidationSeverity.ERROR,
                    ValidationObjectType.PROCESS, dsl.processKey(),
                    "流程关联的表单版本不存在或未发布。", "选择一个已发布表单版本。"));
        } else {
            FormSchema schema = formSchemaCodec.read(formVersion.getSchemaJson());
            schema.fields().forEach(field -> fields.put(field.stableKey(), field));
            deprecated.addAll(deprecatedKeys(formVersion, fields.keySet()));
        }
        ProcessValidationContext context = new ProcessValidationContext(dsl, Map.copyOf(fields), Set.copyOf(deprecated));
        rules.forEach(rule -> issues.addAll(rule.validate(context)));
        return ValidationReport.of(dsl.processKey(), issues);
    }

    private Set<String> deprecatedKeys(FormVersion referencedVersion, Set<String> referencedKeys) {
        FormDefinition definition = formDefinitionMapper.selectById(referencedVersion.getFormDefinitionId());
        if (definition == null || definition.getActiveVersionId() == null
                || definition.getActiveVersionId().equals(referencedVersion.getId())) {
            return Set.of();
        }
        FormVersion activeVersion = formVersionMapper.selectById(definition.getActiveVersionId());
        if (activeVersion == null) return Set.of();
        Set<String> activeKeys = new HashSet<>();
        formSchemaCodec.read(activeVersion.getSchemaJson()).fields()
                .forEach(field -> activeKeys.add(field.stableKey()));
        Set<String> result = new HashSet<>(referencedKeys);
        result.removeAll(activeKeys);
        return result;
    }
}
