package com.campusworkflow.workflowdesign.application;

import com.campusworkflow.audit.application.AuditService;
import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowdesign.api.WorkflowRequests;
import com.campusworkflow.workflowdesign.domain.WorkflowDefinition;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.infrastructure.WorkflowDefinitionMapper;
import com.campusworkflow.workflowdesign.infrastructure.ProcessVersionMapper;
import com.campusworkflow.workflowdesign.validation.ProcessDslValidator;
import com.campusworkflow.workflowdesign.validation.ValidationIssue;
import com.campusworkflow.workflowdesign.validation.ValidationObjectType;
import com.campusworkflow.workflowdesign.validation.ValidationReport;
import com.campusworkflow.workflowdesign.validation.ValidationSeverity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkflowDefinitionPublicationTest {
    private final WorkflowDefinitionMapper mapper = mock(WorkflowDefinitionMapper.class);
    private final ProcessDslCodec codec = mock(ProcessDslCodec.class);
    private final ProcessDslValidator validator = mock(ProcessDslValidator.class);
    private final AuditService audit = mock(AuditService.class);
    private final ProcessVersionMapper versionMapper = mock(ProcessVersionMapper.class);
    private final WorkflowDefinitionService service = new WorkflowDefinitionService(
            mapper, codec, validator, audit, versionMapper);
    private final ProcessDsl dsl = new ProcessDsl("1.0", "TEST_PROCESS", "Test", 1L, List.of(), List.of());
    private final AuthenticatedUser actor = new AuthenticatedUser(9L, "reviewer", "", "Reviewer",
            true, List.of("PROCESS_REVIEWER"), List.of("workflow:review"));

    @Test
    void blocksPublicationWhenAnyErrorExists() {
        stub(ValidationReport.of("TEST_PROCESS", List.of(issue(ValidationSeverity.ERROR))));
        assertThatThrownBy(() -> service.publish(1L, new WorkflowRequests.Publish(true), actor))
                .isInstanceOf(BusinessException.class).hasMessageContaining("cannot be published");
    }

    @Test
    void requiresExplicitWarningConfirmationThenPublishesImmutableDefinition() {
        stub(ValidationReport.of("TEST_PROCESS", List.of(issue(ValidationSeverity.WARNING))));
        assertThatThrownBy(() -> service.publish(1L, new WorkflowRequests.Publish(false), actor))
                .isInstanceOf(BusinessException.class).hasMessageContaining("explicitly confirmed");

        WorkflowDefinition published = service.publish(1L, new WorkflowRequests.Publish(true), actor).dsl() == dsl
                ? mapper.selectById(1L) : null;
        assertThat(published).isNotNull();
        assertThat(published.getStatus()).isEqualTo("PUBLISHED");
        assertThat(published.getWarningsConfirmed()).isTrue();
        verify(mapper).updateById(published);
    }

    @Test
    void designerCannotPublishOwnVersion() {
        WorkflowDefinition definition = new WorkflowDefinition();
        definition.setId(2L); definition.setCode("TEST_PROCESS"); definition.setName("Test");
        definition.setStatus("PENDING_REVIEW"); definition.setLifecycleStatus("PENDING_REVIEW");
        definition.setCreatedBy(9L); definition.setDslJson("{}");
        when(mapper.selectById(2L)).thenReturn(definition);
        when(codec.read("{}")).thenReturn(dsl);
        when(validator.validate(dsl)).thenReturn(ValidationReport.of("TEST_PROCESS", List.of()));
        assertThatThrownBy(() -> service.publish(2L, new WorkflowRequests.Publish(true), actor))
                .isInstanceOf(BusinessException.class).hasMessageContaining("own version");
    }

    private void stub(ValidationReport report) {
        WorkflowDefinition definition = new WorkflowDefinition();
        definition.setId(1L);
        definition.setCode("TEST_PROCESS");
        definition.setName("Test");
        definition.setStatus("DRAFT");
        definition.setDslJson("{}");
        definition.setVersion(0);
        when(mapper.selectById(1L)).thenReturn(definition);
        when(codec.read("{}")).thenReturn(dsl);
        when(validator.validate(dsl)).thenReturn(report);
        when(mapper.updateById(definition)).thenReturn(1);
        when(versionMapper.maxVersionNo(1L)).thenReturn(0);
        when(versionMapper.insert(org.mockito.ArgumentMatchers.any(
                com.campusworkflow.workflowdesign.domain.ProcessVersion.class))).thenAnswer(invocation -> {
            com.campusworkflow.workflowdesign.domain.ProcessVersion version = invocation.getArgument(0);
            version.setId(10L);
            return 1;
        });
    }

    private ValidationIssue issue(ValidationSeverity severity) {
        return new ValidationIssue("TEST", severity, ValidationObjectType.PROCESS,
                "TEST_PROCESS", "test", null);
    }
}
