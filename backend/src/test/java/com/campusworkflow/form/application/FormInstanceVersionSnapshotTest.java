package com.campusworkflow.form.application;

import com.campusworkflow.audit.application.AuditService;
import com.campusworkflow.form.domain.FormInstance;
import com.campusworkflow.form.domain.FormVersion;
import com.campusworkflow.form.domain.FormInstanceRevision;
import com.campusworkflow.form.infrastructure.FormDefinitionMapper;
import com.campusworkflow.form.infrastructure.FormInstanceMapper;
import com.campusworkflow.form.infrastructure.FormVersionMapper;
import com.campusworkflow.form.schema.FieldType;
import com.campusworkflow.form.schema.FormFieldDefinition;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.form.validation.FormDataValidator;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FormInstanceVersionSnapshotTest {
    @Test
    void displaysInstanceUsingItsOriginalVersionSchema() {
        var objectMapper = JsonMapper.builder().findAndAddModules().build();
        FormSchemaCodec codec = new FormSchemaCodec(objectMapper);
        FormVersionMapper versionMapper = mock(FormVersionMapper.class);
        FormInstanceMapper instanceMapper = mock(FormInstanceMapper.class);
        FormVersion oldVersion = new FormVersion();
        oldVersion.setId(11L);
        oldVersion.setVersionNo(1);
        oldVersion.setSchemaJson(codec.write(new FormSchema("Old schema", null, List.of(
                new FormFieldDefinition("secret", "Secret", FieldType.TEXT, true, null, null,
                        List.of(), null, null, null, null, null, null,
                        true, false, false, List.of(), null)
        ))));
        FormInstance instance = new FormInstance();
        instance.setId(5L);
        instance.setFormDefinitionId(2L);
        instance.setFormVersionId(11L);
        instance.setCurrentRevisionId(21L);
        instance.setApplicantUserId(3L);
        FormInstanceRevision revision = new FormInstanceRevision();
        revision.setId(21L);
        revision.setDataJson("{\"secret\":\"original\"}");
        FormRevisionService revisionService = mock(FormRevisionService.class);
        when(revisionService.required(21L)).thenReturn(revision);
        when(versionMapper.selectById(11L)).thenReturn(oldVersion);
        when(instanceMapper.selectById(5L)).thenReturn(instance);
        FormInstanceService service = new FormInstanceService(
                mock(FormDefinitionMapper.class), versionMapper, instanceMapper, codec,
                mock(FormDataValidator.class), objectMapper, mock(AuditService.class), revisionService);
        AuthenticatedUser applicant = new AuthenticatedUser(
                3L, "student", "", "Student", true, List.of("STUDENT"), List.of("form:submit"));

        var view = service.get(5L, applicant);

        assertThat(view.formVersionId()).isEqualTo(11L);
        assertThat(view.schema().title()).isEqualTo("Old schema");
        assertThat(view.data().get("secret").asText()).isEqualTo("******");
    }
}
