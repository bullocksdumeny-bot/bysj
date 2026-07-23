package com.campusworkflow.demo;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowruntime.api.RuntimeRequests;
import com.campusworkflow.workflowruntime.api.RuntimeViews;
import com.campusworkflow.workflowruntime.application.WorkflowRuntimeService;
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

import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest @ActiveProfiles({"test","demo"})
@EnabledIfEnvironmentVariable(named="RUN_EXTERNAL_INTEGRATION",matches="true")
class DemoWorkflowLifecycleMySqlIntegrationTest {
    @Autowired WorkflowRuntimeService runtime; @Autowired JdbcTemplate jdbc; @Autowired ObjectMapper json; @Autowired TaskInstanceMapper tasks;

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
    private Map<String,com.fasterxml.jackson.databind.JsonNode> data(int days){return Map.of("leaveType",json.valueToTree("PERSONAL"),"startTime",json.valueToTree("2026-07-24T09:00:00+08:00"),"endTime",json.valueToTree("2026-07-28T18:00:00+08:00"),"leaveDays",json.valueToTree(days),"reason",json.valueToTree("demo"),"offCampus",json.valueToTree("false"));}
    private RuntimeViews.Instance handle(RuntimeViews.Instance i,String user,TaskAction action){TaskInstance t=pending(i.id());return runtime.handleTask(t.getId(),new RuntimeRequests.HandleTask(action,"demo"),actor(user));}
    private TaskInstance pending(Long id){return tasks.selectList(new LambdaQueryWrapper<TaskInstance>().eq(TaskInstance::getProcessInstanceId,id).eq(TaskInstance::getStatus,"PENDING")).stream().findFirst().orElseThrow();}
    private AuthenticatedUser actor(String u){Long id=jdbc.queryForObject("SELECT id FROM identity_user WHERE username=?",Long.class,u);return new AuthenticatedUser(id,u,u,u,true,List.of(),List.of("workflow:apply","workflow:task:handle","workflow:instance:read"));}
}
