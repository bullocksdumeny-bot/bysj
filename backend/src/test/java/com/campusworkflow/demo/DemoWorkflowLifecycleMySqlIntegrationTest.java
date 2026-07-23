package com.campusworkflow.demo;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowruntime.api.RuntimeRequests;
import com.campusworkflow.workflowruntime.api.RuntimeViews;
import com.campusworkflow.workflowruntime.application.WorkflowRuntimeService;
import com.campusworkflow.workflowruntime.domain.TaskAction;
import com.campusworkflow.workflowruntime.domain.TaskInstance;
import com.campusworkflow.workflowruntime.infrastructure.TaskInstanceMapper;
import com.campusworkflow.workflowdesign.application.WorkflowDefinitionService;
import com.campusworkflow.workflowdesign.application.ProcessDslCodec;
import com.campusworkflow.workflowdesign.api.WorkflowRequests;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.dsl.ProcessEdge;
import com.campusworkflow.workflowdesign.dsl.StructuredCondition;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest @ActiveProfiles({"test","demo"})
@EnabledIfEnvironmentVariable(named="RUN_EXTERNAL_INTEGRATION",matches="true")
class DemoWorkflowLifecycleMySqlIntegrationTest {
    @Autowired WorkflowRuntimeService runtime; @Autowired JdbcTemplate jdbc; @Autowired ObjectMapper json; @Autowired TaskInstanceMapper tasks; @Autowired WorkflowDefinitionService definitions; @Autowired ProcessDslCodec dslCodec;

    @Test void leaveReturnCreatesImmutableRevisionAndRecomputesFromStart(){
        Long definition=jdbc.queryForObject("SELECT id FROM workflow_definition WHERE code='DEMO_LEAVE'",Long.class);
        RuntimeViews.Instance first=runtime.start(definition,new RuntimeRequests.Start(data(5)),actor("student"));
        assertThat(first.currentRound()).isEqualTo(1); assertThat(first.formRevisions()).hasSize(1);
        RuntimeViews.Instance leader=handle(first,"counselor",TaskAction.APPROVE);
        Long firstLeaderTask=pending(leader.id()).getId();
        RuntimeViews.Instance waiting=runtime.handleTask(firstLeaderTask,new RuntimeRequests.HandleTask(TaskAction.RETURN_FOR_MODIFICATION,"change"),actor("college-leader"));
        assertThat(waiting.status()).isEqualTo("WAITING_RESUBMISSION"); assertThat(waiting.currentRound()).isEqualTo(1);
        assertThat(tasks.selectList(new LambdaQueryWrapper<TaskInstance>().eq(TaskInstance::getProcessInstanceId,waiting.id()).eq(TaskInstance::getStatus,"PENDING"))).isEmpty();
        Long revision1=waiting.formRevisions().get(0).id(); String revision1Json=waiting.formRevisions().get(0).data().toString();
        RuntimeViews.Instance second=runtime.resubmit(waiting.id(),new RuntimeRequests.Resubmit(data(2)),actor("student"));
        assertThat(second.currentRound()).isEqualTo(2); assertThat(second.formRevisions()).hasSize(2); assertThat(second.formRevisions().get(0).id()).isEqualTo(revision1); assertThat(second.formRevisions().get(0).data().toString()).isEqualTo(revision1Json); assertThat(second.formRevisions().get(0).data().get("leaveDays").asInt()).isEqualTo(5); assertThat(second.formRevisions().get(1).data().get("leaveDays").asInt()).isEqualTo(2);
        assertThat(second.currentNodeId()).isEqualTo("counselor"); Long round2Task=pending(second.id()).getId(); assertThat(round2Task).isNotEqualTo(firstLeaderTask);
        RuntimeViews.Instance done=handle(second,"counselor",TaskAction.APPROVE); assertThat(done.status()).isEqualTo("COMPLETED"); assertThat(done.history()).anyMatch(h->h.roundNumber()==1&&h.detail().path("actualValue").asInt()==5); assertThat(done.history()).anyMatch(h->h.roundNumber()==2&&h.detail().path("actualValue").asInt()==2); assertThat(tasks.selectList(new LambdaQueryWrapper<TaskInstance>().eq(TaskInstance::getProcessInstanceId,done.id()).eq(TaskInstance::getStatus,"PENDING"))).isEmpty();
    }
    @Test void shouldKeepRunningInstanceOnV1AfterPublishingV2(){
        Long definition=jdbc.queryForObject("SELECT id FROM workflow_definition WHERE code='DEMO_EQUIPMENT'",Long.class); Long v1=jdbc.queryForObject("SELECT active_version_id FROM workflow_definition WHERE id=?",Long.class,definition); String snapshot=jdbc.queryForObject("SELECT dsl_json FROM process_version WHERE id=?",String.class,v1);
        try { RuntimeViews.Instance old=runtime.start(definition,new RuntimeRequests.Start(equipment()),actor("student"));
        AuthenticatedUser designer=actor("designer"), reviewer=actor("reviewer"), tester=actor("safety-reviewer");
        definitions.createRevision(definition,designer); ProcessDsl oldDsl=dslCodec.read(snapshot); List<ProcessEdge> edges=oldDsl.safeEdges().stream().map(e->e.condition()!=null&&"deviceValue".equals(e.condition().fieldKey())?new ProcessEdge(e.id(),e.sourceNodeId(),e.targetNodeId(),e.label(),new StructuredCondition("deviceValue",e.condition().operator(),json.valueToTree(8000)),e.defaultBranch()):e).toList(); ProcessDsl changedDsl=new ProcessDsl(oldDsl.dslVersion(),oldDsl.processKey(),oldDsl.name(),oldDsl.formVersionId(),oldDsl.nodes(),edges); definitions.update(definition,new WorkflowRequests.Update(changedDsl.name(),changedDsl.name(),changedDsl),designer); definitions.readyForTest(definition,designer); definitions.testPassed(definition,new WorkflowRequests.TestResult("demo"),tester); definitions.submitReview(definition,new WorkflowRequests.Review("approved"),designer); definitions.publish(definition,new WorkflowRequests.Publish(false,"approved"),reviewer);
        Long v2=jdbc.queryForObject("SELECT active_version_id FROM workflow_definition WHERE id=?",Long.class,definition); assertThat(v2).isNotEqualTo(v1); assertThat(jdbc.queryForObject("SELECT dsl_json FROM process_version WHERE id=?",String.class,v1)).isEqualTo(snapshot); RuntimeViews.Instance newer=runtime.start(definition,new RuntimeRequests.Start(equipment()),actor("student")); assertThat(old.processVersionId()).isEqualTo(v1); assertThat(newer.processVersionId()).isEqualTo(v2); assertThat(jdbc.queryForObject("SELECT JSON_EXTRACT(dsl_json,'$.edges[2].condition.value') FROM process_version WHERE id=?",String.class,v1)).contains("5000"); assertThat(jdbc.queryForObject("SELECT JSON_EXTRACT(dsl_json,'$.edges[2].condition.value') FROM process_version WHERE id=?",String.class,v2)).contains("8000");
        } finally { jdbc.update("UPDATE workflow_definition SET active_version_id=? WHERE id=?",v1,definition); }
    }
    private Map<String,com.fasterxml.jackson.databind.JsonNode> data(int days){return Map.of("leaveType",json.valueToTree("PERSONAL"),"startTime",json.valueToTree("2026-07-24T09:00:00+08:00"),"endTime",json.valueToTree("2026-07-28T18:00:00+08:00"),"leaveDays",json.valueToTree(days),"reason",json.valueToTree("demo"),"offCampus",json.valueToTree("false"));}
    private Map<String,com.fasterxml.jackson.databind.JsonNode> equipment(){return Map.of("deviceName",json.valueToTree("Microscope"),"deviceCode",json.valueToTree("EQ-1"),"deviceValue",json.valueToTree(5001),"borrowReason",json.valueToTree("demo"),"borrowTime",json.valueToTree("2026-07-24T09:00:00+08:00"),"expectedReturnTime",json.valueToTree("2026-07-25T18:00:00+08:00"));}
    private RuntimeViews.Instance handle(RuntimeViews.Instance i,String user,TaskAction action){TaskInstance t=pending(i.id());return runtime.handleTask(t.getId(),new RuntimeRequests.HandleTask(action,"demo"),actor(user));}
    private TaskInstance pending(Long id){return tasks.selectList(new LambdaQueryWrapper<TaskInstance>().eq(TaskInstance::getProcessInstanceId,id).eq(TaskInstance::getStatus,"PENDING")).stream().findFirst().orElseThrow();}
    private AuthenticatedUser actor(String u){Long id=jdbc.queryForObject("SELECT id FROM identity_user WHERE username=?",Long.class,u);return new AuthenticatedUser(id,u,u,u,true,List.of(),List.of("workflow:apply","workflow:task:handle","workflow:instance:read"));}
}
