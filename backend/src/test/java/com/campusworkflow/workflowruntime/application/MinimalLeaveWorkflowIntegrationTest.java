package com.campusworkflow.workflowruntime.application;

import com.campusworkflow.form.application.FormSchemaCodec;
import com.campusworkflow.form.schema.FieldType;
import com.campusworkflow.form.schema.FormFieldDefinition;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.identity.assignee.AssigneeRuleType;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowdesign.application.ProcessDslCodec;
import com.campusworkflow.workflowdesign.dsl.CanvasPosition;
import com.campusworkflow.workflowdesign.dsl.ConditionOperator;
import com.campusworkflow.workflowdesign.dsl.ProcessAssigneeRule;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.dsl.ProcessEdge;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import com.campusworkflow.workflowdesign.dsl.StructuredCondition;
import com.campusworkflow.workflowruntime.api.RuntimeRequests;
import com.campusworkflow.workflowruntime.api.RuntimeViews;
import com.campusworkflow.workflowruntime.domain.TaskAction;
import com.campusworkflow.workflowruntime.domain.TaskInstance;
import com.campusworkflow.workflowruntime.infrastructure.TaskInstanceMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "RUN_EXTERNAL_INTEGRATION", matches = "true")
class MinimalLeaveWorkflowIntegrationTest {
    @Autowired WorkflowRuntimeService service;
    @Autowired JdbcTemplate jdbc;
    @Autowired ProcessDslCodec dslCodec;
    @Autowired FormSchemaCodec schemaCodec;
    @Autowired ObjectMapper json;
    @Autowired TaskInstanceMapper taskMapper;

    @Test
    void routesThreeLeaveRangesAndKeepsConditionExplanationConsistent() {
        Fixture fixture = fixture("routes");

        RuntimeViews.Instance shortLeave = start(fixture, 2);
        RuntimeViews.Instance mediumLeave = start(fixture, 5);
        RuntimeViews.Instance longLeave = start(fixture, 8);

        assertThat(shortLeave.currentNodeId()).isEqualTo("shortApproval");
        assertThat(mediumLeave.currentNodeId()).isEqualTo("mediumApproval");
        assertThat(longLeave.currentNodeId()).isEqualTo("longApproval");
        RuntimeViews.History explanation = mediumLeave.history().stream()
                .filter(item -> item.eventType().equals("CONDITION_EVALUATED"))
                .filter(item -> item.detail().path("result").asBoolean())
                .findFirst().orElseThrow();
        assertThat(explanation.detail().path("fieldKey").asText()).isEqualTo("days");
        assertThat(explanation.detail().path("actualValue").asInt()).isEqualTo(5);
        assertThat(explanation.detail().path("operator").asText()).isEqualTo("lte");
        assertThat(explanation.detail().path("comparisonValue").asInt()).isEqualTo(7);
    }

    @Test
    void supportsApprovalRejectionAndReturnForApplicantModification() {
        Fixture fixture = fixture("actions");
        RuntimeViews.Instance approved = start(fixture, 2);
        RuntimeViews.Instance rejected = start(fixture, 8);
        RuntimeViews.Instance returned = start(fixture, 5);

        assertThat(handle(fixture, approved, TaskAction.APPROVE).status()).isEqualTo("COMPLETED");
        assertThat(handle(fixture, rejected, TaskAction.REJECT).status()).isEqualTo("REJECTED");
        RuntimeViews.Instance waiting = handle(fixture, returned, TaskAction.RETURN_FOR_MODIFICATION);
        assertThat(waiting.status()).isEqualTo("WAITING_RESUBMISSION");
        assertThat(waiting.currentRound()).isEqualTo(1);

        RuntimeViews.Instance resubmitted = service.resubmit(waiting.id(),
                new RuntimeRequests.Resubmit(Map.of("days", json.valueToTree(2), "reason", json.valueToTree("updated"))),
                fixture.student);
        assertThat(resubmitted.status()).isEqualTo("RUNNING");
        assertThat(resubmitted.currentNodeId()).isEqualTo("shortApproval");
        assertThat(resubmitted.currentRound()).isEqualTo(2);
        assertThat(resubmitted.formData().get("days").asInt()).isEqualTo(2);
        assertThat(resubmitted.formRevisions()).hasSize(2);
        assertThat(resubmitted.formRevisions().get(0).data().get("days").asInt()).isEqualTo(5);
        assertThat(resubmitted.formRevisions().get(1).data().get("days").asInt()).isEqualTo(2);
        assertThat(resubmitted.currentFormRevisionId()).isEqualTo(resubmitted.formRevisions().get(1).id());
        assertThat(resubmitted.history()).anyMatch(item ->
                item.roundNumber() == 1 && item.eventType().equals("TASK_RETURNED"));
        assertThat(resubmitted.history()).anyMatch(item ->
                item.roundNumber() == 1 && item.eventType().equals("CONDITION_EVALUATED")
                        && item.detail().path("actualValue").asInt() == 5);
        assertThat(resubmitted.history()).anyMatch(item ->
                item.roundNumber() == 2 && item.eventType().equals("CONDITION_EVALUATED")
                        && item.detail().path("actualValue").asInt() == 2);
    }

    @Test
    void duplicateAndConcurrentHandlingAllowExactlyOneWinner() throws Exception {
        Fixture fixture = fixture("concurrency");
        RuntimeViews.Instance instance = start(fixture, 2);
        Long taskId = pendingTask(instance.id()).getId();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        Callable<Boolean> attempt = () -> {
            ready.countDown();
            go.await();
            try {
                service.handleTask(taskId, new RuntimeRequests.HandleTask(TaskAction.APPROVE, "once"),
                        fixture.leader);
                return true;
            } catch (RuntimeException exception) {
                return false;
            }
        };
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(attempt);
            var second = executor.submit(attempt);
            ready.await();
            go.countDown();
            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(true, false);
        } finally {
            executor.shutdownNow();
        }
        assertThat(service.get(instance.id(), fixture.leader).status()).isEqualTo("COMPLETED");
    }

    @Test
    void oldInstanceRemainsBoundWhenNewVersionBecomesActive() {
        Fixture fixture = fixture("versions");
        RuntimeViews.Instance old = start(fixture, 2);
        ProcessDsl changed = singleApprovalDsl(fixture.formVersionId, fixture.leader.id(), "newApproval");
        jdbc.update("""
                INSERT INTO process_version(process_definition_id, version_no, form_version_id, dsl_json,
                                            published_by, warnings_confirmed)
                VALUES (?, 2, ?, CAST(? AS JSON), ?, FALSE)
                """, fixture.definitionId, fixture.formVersionId, dslCodec.write(changed), fixture.leader.id());
        Long newVersionId = jdbc.queryForObject("SELECT MAX(id) FROM process_version WHERE process_definition_id=?",
                Long.class, fixture.definitionId);
        jdbc.update("UPDATE workflow_definition SET active_version_id=? WHERE id=?", newVersionId, fixture.definitionId);

        RuntimeViews.Instance newer = start(fixture, 2);
        RuntimeViews.Instance oldReloaded = service.get(old.id(), fixture.leader);
        assertThat(oldReloaded.processVersionId()).isEqualTo(fixture.processVersionId);
        assertThat(oldReloaded.currentNodeId()).isEqualTo("shortApproval");
        assertThat(newer.processVersionId()).isEqualTo(newVersionId);
        assertThat(newer.currentNodeId()).isEqualTo("newApproval");
    }

    @Test
    void ccAllowsApplicantRecipientAndActionCompletes() {
        Fixture fixture = fixture("cc_action");
        ProcessAssigneeRule actionAssignee = new ProcessAssigneeRule(
                AssigneeRuleType.SPECIFIED_USER, fixture.leader.id().toString());
        ProcessAssigneeRule ccApplicant = new ProcessAssigneeRule(
                AssigneeRuleType.SPECIFIED_USER, fixture.student.id().toString());
        ProcessDsl dsl = new ProcessDsl("1.0", "MINIMAL_LEAVE", "CC action", fixture.formVersionId,
                List.of(node("start", ProcessNodeType.START, null),
                        node("cc", ProcessNodeType.CC, ccApplicant),
                        node("action", ProcessNodeType.ACTION, actionAssignee),
                        node("end", ProcessNodeType.END, null)),
                List.of(edge("e1", "start", "cc", null, false),
                        edge("e2", "cc", "action", null, false),
                        edge("e3", "action", "end", null, false)));
        jdbc.update("UPDATE process_version SET dsl_json=CAST(? AS JSON) WHERE id=?",
                dslCodec.write(dsl), fixture.processVersionId);

        RuntimeViews.Instance instance = start(fixture, 2);
        assertThat(instance.currentNodeId()).isEqualTo("action");
        Integer notifications = jdbc.queryForObject(
                "SELECT COUNT(*) FROM cc_notification WHERE process_instance_id=? AND recipient_user_id=?",
                Integer.class, instance.id(), fixture.student.id());
        assertThat(notifications).isEqualTo(1);
        assertThat(handle(fixture, instance, TaskAction.COMPLETE).status()).isEqualTo("COMPLETED");
    }

    @Test
    void applicantCannotBeAssignedOwnApprovalTask() {
        Fixture fixture = fixture("self_approval");
        ProcessDsl dsl = singleApprovalDsl(fixture.formVersionId, fixture.student.id(), "selfApproval");
        jdbc.update("UPDATE process_version SET dsl_json=CAST(? AS JSON) WHERE id=?",
                dslCodec.write(dsl), fixture.processVersionId);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> start(fixture, 2))
                .isInstanceOf(com.campusworkflow.common.exception.BusinessException.class)
                .hasMessageContaining("no eligible user");
        Integer instances = jdbc.queryForObject(
                "SELECT COUNT(*) FROM process_instance WHERE process_definition_id=?",
                Integer.class, fixture.definitionId);
        assertThat(instances).isZero();
    }

    private RuntimeViews.Instance start(Fixture fixture, int days) {
        return service.start(fixture.definitionId,
                new RuntimeRequests.Start(Map.of("days", json.valueToTree(days),
                        "reason", json.valueToTree("leave"))), fixture.student);
    }

    private RuntimeViews.Instance handle(Fixture fixture, RuntimeViews.Instance instance, TaskAction action) {
        return service.handleTask(pendingTask(instance.id()).getId(),
                new RuntimeRequests.HandleTask(action, action.name()), fixture.leader);
    }

    private TaskInstance pendingTask(Long instanceId) {
        return taskMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TaskInstance>()
                        .eq(TaskInstance::getProcessInstanceId, instanceId)
                        .eq(TaskInstance::getStatus, "PENDING"))
                .stream().findFirst().orElseThrow();
    }

    private Fixture fixture(String prefix) {
        String suffix = prefix + "_" + System.nanoTime();
        jdbc.update("INSERT INTO identity_user(username,password_hash,display_name,enabled) VALUES (?,?,?,TRUE)",
                "student_" + suffix, "unused", "Student");
        Long studentId = jdbc.queryForObject("SELECT id FROM identity_user WHERE username=?",
                Long.class, "student_" + suffix);
        jdbc.update("INSERT INTO identity_user(username,password_hash,display_name,enabled) VALUES (?,?,?,TRUE)",
                "leader_" + suffix, "unused", "Leader");
        Long leaderId = jdbc.queryForObject("SELECT id FROM identity_user WHERE username=?",
                Long.class, "leader_" + suffix);

        FormSchema schema = new FormSchema("Leave", null, List.of(
                field("days", FieldType.NUMBER, BigDecimal.ONE, new BigDecimal("30")),
                field("reason", FieldType.TEXT, null, null)));
        jdbc.update("""
                INSERT INTO form_definition(code,name,status,created_by,version)
                VALUES (?,?,'PUBLISHED',?,0)
                """, ("FORM_" + suffix).toUpperCase(), "Leave form", leaderId);
        Long formDefinitionId = jdbc.queryForObject("SELECT MAX(id) FROM form_definition", Long.class);
        jdbc.update("""
                INSERT INTO form_version(form_definition_id,version_no,status,schema_json,created_by,published_by,published_at)
                VALUES (?,1,'PUBLISHED',CAST(? AS JSON),?,?,CURRENT_TIMESTAMP(6))
                """, formDefinitionId, schemaCodec.write(schema), leaderId, leaderId);
        Long formVersionId = jdbc.queryForObject("SELECT MAX(id) FROM form_version", Long.class);
        jdbc.update("UPDATE form_definition SET active_version_id=? WHERE id=?", formVersionId, formDefinitionId);

        jdbc.update("""
                INSERT INTO workflow_definition(code,name,form_version_id,status,dsl_json,created_by,updated_by,version,
                                                published_by,published_at,warnings_confirmed)
                VALUES (?, ?, ?, 'PUBLISHED', JSON_OBJECT(), ?, ?, 0, ?, CURRENT_TIMESTAMP(6), FALSE)
                """, ("PROCESS_" + suffix).toUpperCase(), "Minimal leave", formVersionId, leaderId, leaderId, leaderId);
        Long definitionId = jdbc.queryForObject("SELECT MAX(id) FROM workflow_definition", Long.class);
        ProcessDsl dsl = leaveDsl(formVersionId, leaderId);
        jdbc.update("UPDATE workflow_definition SET dsl_json=CAST(? AS JSON) WHERE id=?",
                dslCodec.write(dsl), definitionId);
        jdbc.update("""
                INSERT INTO process_version(process_definition_id,version_no,form_version_id,dsl_json,
                                            published_by,warnings_confirmed)
                VALUES (?,1,?,CAST(? AS JSON),?,FALSE)
                """, definitionId, formVersionId, dslCodec.write(dsl), leaderId);
        Long processVersionId = jdbc.queryForObject("SELECT MAX(id) FROM process_version", Long.class);
        jdbc.update("UPDATE workflow_definition SET active_version_id=? WHERE id=?", processVersionId, definitionId);
        return new Fixture(definitionId, processVersionId, formVersionId,
                actor(studentId, "student"), actor(leaderId, "leader"));
    }

    private ProcessDsl leaveDsl(Long formVersionId, Long leaderId) {
        ProcessAssigneeRule assignee = new ProcessAssigneeRule(AssigneeRuleType.SPECIFIED_USER, leaderId.toString());
        List<ProcessNode> nodes = List.of(
                node("start", ProcessNodeType.START, null),
                node("route", ProcessNodeType.CONDITION, null),
                node("shortApproval", ProcessNodeType.APPROVAL, assignee),
                node("mediumApproval", ProcessNodeType.APPROVAL, assignee),
                node("longApproval", ProcessNodeType.APPROVAL, assignee),
                node("end", ProcessNodeType.END, null));
        return new ProcessDsl("1.0", "MINIMAL_LEAVE", "Minimal leave", formVersionId, nodes, List.of(
                edge("e1", "start", "route", null, false),
                edge("e2", "route", "shortApproval",
                        new StructuredCondition("days", ConditionOperator.LTE, json.valueToTree(3)), false),
                edge("e3", "route", "mediumApproval",
                        new StructuredCondition("days", ConditionOperator.LTE, json.valueToTree(7)), false),
                edge("e4", "route", "longApproval", null, true),
                edge("e5", "shortApproval", "end", null, false),
                edge("e6", "mediumApproval", "end", null, false),
                edge("e7", "longApproval", "end", null, false)));
    }

    private ProcessDsl singleApprovalDsl(Long formVersionId, Long leaderId, String nodeId) {
        ProcessAssigneeRule assignee = new ProcessAssigneeRule(AssigneeRuleType.SPECIFIED_USER, leaderId.toString());
        return new ProcessDsl("1.0", "MINIMAL_LEAVE", "Minimal leave v2", formVersionId,
                List.of(node("start", ProcessNodeType.START, null), node(nodeId, ProcessNodeType.APPROVAL, assignee),
                        node("end", ProcessNodeType.END, null)),
                List.of(edge("e1", "start", nodeId, null, false),
                        edge("e2", nodeId, "end", null, false)));
    }

    private ProcessNode node(String id, ProcessNodeType type, ProcessAssigneeRule assignee) {
        return new ProcessNode(id, type, id, new CanvasPosition(0, 0), assignee, null, null);
    }

    private ProcessEdge edge(String id, String source, String target,
                             StructuredCondition condition, boolean defaultBranch) {
        return new ProcessEdge(id, source, target, null, condition, defaultBranch);
    }

    private FormFieldDefinition field(String key, FieldType type, BigDecimal min, BigDecimal max) {
        return new FormFieldDefinition(key, key, type, true, null, null, List.of(), min, max,
                null, null, null, null, false, false, true, List.of(), null);
    }

    private AuthenticatedUser actor(Long id, String username) {
        return new AuthenticatedUser(id, username, "", username, true, List.of(), List.of(
                "workflow:apply", "workflow:task:handle", "workflow:instance:read"));
    }

    private record Fixture(Long definitionId, Long processVersionId, Long formVersionId,
                           AuthenticatedUser student, AuthenticatedUser leader) {
    }
}
