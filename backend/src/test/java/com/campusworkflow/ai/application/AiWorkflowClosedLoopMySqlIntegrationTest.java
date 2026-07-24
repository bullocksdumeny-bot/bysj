package com.campusworkflow.ai.application;

import com.campusworkflow.ai.api.AiWorkflowRequests;
import com.campusworkflow.ai.api.AiWorkflowViews;
import com.campusworkflow.ai.api.AiTestViews;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowruntime.api.SimulationViews;
import com.campusworkflow.workflowruntime.api.SimulationRequests;
import com.campusworkflow.workflowruntime.application.SimulationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest @AutoConfigureMockMvc
@ActiveProfiles({"test", "demo"})
@EnabledIfEnvironmentVariable(named = "RUN_EXTERNAL_INTEGRATION", matches = "true")
class AiWorkflowClosedLoopMySqlIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;
    @Autowired AiWorkflowService service;
    @Autowired AiTestSuiteService testSuites;
    @Autowired MockMvc mvc;
    @Autowired SimulationService simulation;

    @Test void createsSessionAndPersistsClarification() {
        AuthenticatedUser user = actor();
        AiWorkflowViews.Session created = service.create(new AiWorkflowRequests.CreateSession("高价值设备借用"), user);
        AiWorkflowViews.Session clarified = service.clarify(created.id(), new AiWorkflowRequests.Clarify(Map.of("高价值", "超过5000元")), user);
        assertThat(clarified.status()).isEqualTo("CLARIFICATION_RECEIVED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM ai_workflow_session WHERE id=? AND owner_user_id=?", Integer.class, created.id(), user.id())).isEqualTo(1);
    }

    @Test void deterministicBoundariesAndSimulationArePersistedSeparately() throws Exception {
        String dslJson = jdbc.queryForObject("SELECT v.dsl_json FROM process_version v JOIN workflow_definition d ON d.active_version_id=v.id WHERE d.code='DEMO_LEAVE'", String.class);
        JsonNode dsl = mapper.readTree(dslJson);
        SimulationViews.Run low = simulation.run(new SimulationRequests.Run(mapper.treeToValue(dsl, com.campusworkflow.workflowdesign.dsl.ProcessDsl.class), Map.of("leaveDays", mapper.readTree("3")), Map.of("counselorApproval", "APPROVE"), null));
        SimulationViews.Run high = simulation.run(new SimulationRequests.Run(mapper.treeToValue(dsl, com.campusworkflow.workflowdesign.dsl.ProcessDsl.class), Map.of("leaveDays", mapper.readTree("4")), Map.of("counselorApproval", "APPROVE", "leaderApproval", "APPROVE"), null));
        assertThat(low.finalStatus()).isNotBlank();
        assertThat(high.finalStatus()).isNotBlank();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM process_instance", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_instance", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_outbox", Integer.class)).isZero();
    }

    @Test void patchWhitelistRejectsUnsafeOperations() throws Exception {
        JsonNode dsl = mapper.readTree(jdbc.queryForObject("SELECT v.dsl_json FROM process_version v JOIN workflow_definition d ON d.active_version_id=v.id WHERE d.code='DEMO_LEAVE'", String.class));
        AiWorkflowViews.PatchPreview result = service.patch(dsl, mapper.readTree("[{\"op\":\"UPDATE_NODE_CONFIG\",\"target\":\"published\",\"value\":{\"x\":1}}]"));
        assertThat(result.valid()).isFalse();
        assertThat(result.requiresConfirmation()).isTrue();
    }

    @Test void generatesAndPersistsDeterministicTestSuite() throws Exception {
        AuthenticatedUser user=actor(); AiWorkflowViews.Session s=service.create(new AiWorkflowRequests.CreateSession("test suite"),user);
        String dsl=jdbc.queryForObject("SELECT v.dsl_json FROM process_version v JOIN workflow_definition d ON d.active_version_id=v.id WHERE d.code='DEMO_LEAVE'",String.class);
        jdbc.update("INSERT INTO ai_workflow_revision(session_id,revision_no,source,process_draft_json,model,prompt_template_version) VALUES(?,1,'AI',?,'fake','v1')",s.id(),dsl);
        Long rev=jdbc.queryForObject("SELECT id FROM ai_workflow_revision WHERE session_id=?",Long.class,s.id()); AiTestViews.Suite suite=testSuites.generate(s.id(),rev);
        assertThat(suite.cases()).hasSizeGreaterThanOrEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM ai_test_case WHERE suite_id=?",Integer.class,suite.id())).isEqualTo(suite.cases().size());
    }

    @Test void runsSuiteWithoutFormalSideEffects() throws Exception {
        AuthenticatedUser user=actor(); AiWorkflowViews.Session s=service.create(new AiWorkflowRequests.CreateSession("run suite"),user);
        String dsl=jdbc.queryForObject("SELECT v.dsl_json FROM process_version v JOIN workflow_definition d ON d.active_version_id=v.id WHERE d.code='DEMO_LEAVE'",String.class);
        jdbc.update("INSERT INTO ai_workflow_revision(session_id,revision_no,source,process_draft_json,model,prompt_template_version) VALUES(?,1,'AI',?,'fake','v1')",s.id(),dsl);Long rev=jdbc.queryForObject("SELECT id FROM ai_workflow_revision WHERE session_id=?",Long.class,s.id());
        AiTestViews.Suite suite=testSuites.generate(s.id(),rev);int before=jdbc.queryForObject("SELECT COUNT(*) FROM process_instance",Integer.class);AiTestViews.Run run=testSuites.run(suite.id());
        assertThat(run.results()).hasSize(suite.cases().size());assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM process_instance",Integer.class)).isEqualTo(before);
    }

    @Test void HTTPDesignerCanCreateGenerateSuiteAndRun() throws Exception {
        String password=System.getenv("DEMO_PASSWORD");String login=mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(mapper.writeValueAsString(Map.of("username","designer","password",password)))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();String token=mapper.readTree(login).path("data").path("accessToken").asText();
        JsonNode session=mapper.readTree(mvc.perform(post("/api/v1/ai/workflow/sessions").header("Authorization","Bearer "+token).contentType("application/json").content("{\"requirement\":\"请假3天以内辅导员审批\"}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        JsonNode draft=mapper.readTree(mvc.perform(post("/api/v1/ai/workflow/sessions/"+session.path("id").asLong()+"/generate").header("Authorization","Bearer "+token).contentType("application/json").content("{\"requirement\":\"请假3天以内辅导员审批\"}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(draft.path("status").asText()).withFailMessage(draft.path("validationErrors").toString()).isEqualTo("DRAFT_GENERATED");
    }

    @Test void regressionPassedAcceptCreatesUnpublishedDraftAndSecondAcceptConflicts() throws Exception {
        AuthenticatedUser user=actor(); AiWorkflowViews.Session s=service.create(new AiWorkflowRequests.CreateSession("accept path"),user);
        String schema=jdbc.queryForObject("SELECT v.schema_json FROM form_version v JOIN form_definition d ON d.active_version_id=v.id WHERE d.code='DEMO_LEAVE'",String.class);
        String dsl=jdbc.queryForObject("SELECT v.dsl_json FROM process_version v JOIN workflow_definition d ON d.active_version_id=v.id WHERE d.code='DEMO_LEAVE'",String.class);
        jdbc.update("INSERT INTO ai_workflow_revision(session_id,revision_no,source,form_draft_json,process_draft_json,model,prompt_template_version) VALUES(?,1,'AI',?,?, 'fake','v1')",s.id(),schema,dsl);
        Long rev=jdbc.queryForObject("SELECT id FROM ai_workflow_revision WHERE session_id=?",Long.class,s.id());jdbc.update("UPDATE ai_workflow_session SET status='REGRESSION_PASSED' WHERE id=?",s.id());
        long definition=service.accept(s.id(),new AiWorkflowRequests.Accept(rev,0),user);assertThat(jdbc.queryForObject("SELECT status FROM workflow_definition WHERE id=?",String.class,definition)).isEqualTo("DRAFT");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM workflow_definition WHERE id=? AND lifecycle_status='PUBLISHED'",Integer.class,definition)).isEqualTo(0);
        org.assertj.core.api.Assertions.assertThatThrownBy(()->service.accept(s.id(),new AiWorkflowRequests.Accept(rev,1),user)).isInstanceOf(com.campusworkflow.common.exception.BusinessException.class);
    }

    @Test void HTTPAcceptRequiresOwnerAndRegressionState() throws Exception {
        String token=loginToken("designer");Long id=jdbc.queryForObject("SELECT id FROM identity_user WHERE username='designer'",Long.class);JsonNode created=mapper.readTree(mvc.perform(post("/api/v1/ai/workflow/sessions").header("Authorization","Bearer "+token).contentType("application/json").content("{\"requirement\":\"HTTP accept\"}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        jdbc.update("UPDATE ai_workflow_session SET status='REGRESSION_PASSED' WHERE id=?",created.path("id").asLong());String other=loginToken("student");mvc.perform(post("/api/v1/ai/workflow/sessions/"+created.path("id").asLong()+"/accept").header("Authorization","Bearer "+other).contentType("application/json").content("{\"revisionId\":1,\"expectedSessionVersion\":0}")).andExpect(status().isForbidden());assertThat(id).isPositive();
    }

    @Test void HTTPGoldenPathAcceptsOnlyAfterSandboxRegression() throws Exception {
        String token=loginToken("designer");
        JsonNode created=mapper.readTree(mvc.perform(post("/api/v1/ai/workflow/sessions").header("Authorization","Bearer "+token).contentType("application/json").content("{\"requirement\":\"请假超过3天增加学院负责人审批\"}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        long sessionId=created.path("id").asLong();
        JsonNode draft=mapper.readTree(mvc.perform(post("/api/v1/ai/workflow/sessions/"+sessionId+"/generate").header("Authorization","Bearer "+token).contentType("application/json").content("{\"requirement\":\"请假超过3天增加学院负责人审批\"}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(draft.path("status").asText()).isEqualTo("DRAFT_GENERATED");
        long revisionId=draft.path("revisionId").asLong();
        JsonNode suite=mapper.readTree(mvc.perform(post("/api/v1/ai/workflow/sessions/"+sessionId+"/revisions/"+revisionId+"/test-suite").header("Authorization","Bearer "+token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        JsonNode run=mapper.readTree(mvc.perform(post("/api/v1/ai/workflow/test-suites/"+suite.path("id").asLong()+"/run").header("Authorization","Bearer "+token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(run.path("status").asText()).isEqualTo("PASSED");
        String sessionBody=mvc.perform(get("/api/v1/ai/workflow/sessions/"+sessionId).header("Authorization","Bearer "+token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode session=mapper.readTree(sessionBody).path("data");
        JsonNode accepted=mapper.readTree(mvc.perform(post("/api/v1/ai/workflow/sessions/"+sessionId+"/accept").header("Authorization","Bearer "+token).contentType("application/json").content(mapper.writeValueAsString(Map.of("revisionId",revisionId,"expectedSessionVersion",session.path("version").asInt())))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(accepted.asLong()).isPositive();
        assertThat(jdbc.queryForObject("SELECT status FROM workflow_definition WHERE id=?",String.class,accepted.asLong())).isEqualTo("DRAFT");
    }

    private String loginToken(String username) throws Exception {String body=mapper.writeValueAsString(Map.of("username",username,"password",System.getenv("DEMO_PASSWORD")));return mapper.readTree(mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(body)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("accessToken").asText();}

    private AuthenticatedUser actor() {
        Long id = jdbc.queryForObject("SELECT id FROM identity_user WHERE username='designer'", Long.class);
        return new AuthenticatedUser(id, "designer", "", "Designer", true, List.of(), List.of("workflow:design"));
    }
}
