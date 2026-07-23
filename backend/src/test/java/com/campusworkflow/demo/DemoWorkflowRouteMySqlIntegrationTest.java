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

@SpringBootTest
@ActiveProfiles({"test", "demo"})
@EnabledIfEnvironmentVariable(named="RUN_EXTERNAL_INTEGRATION", matches="true")
class DemoWorkflowRouteMySqlIntegrationTest {
    @Autowired WorkflowRuntimeService runtime;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired TaskInstanceMapper tasks;

    @Test void leaveThreeAndFourDaysUseDifferentRoutes() {
        RuntimeViews.Instance three = start("DEMO_LEAVE", Map.of("leaveType","PERSONAL","startTime","2026-07-24T09:00:00+08:00","endTime","2026-07-26T18:00:00+08:00","leaveDays",3,"reason","leave","offCampus","false"));
        RuntimeViews.Instance four = start("DEMO_LEAVE", Map.of("leaveType","PERSONAL","startTime","2026-07-24T09:00:00+08:00","endTime","2026-07-27T18:00:00+08:00","leaveDays",4,"reason","leave","offCampus","false"));
        RuntimeViews.Instance threeDone = approve(three, "counselor");
        RuntimeViews.Instance fourNext = approve(four, "counselor");
        assertThat(threeDone.status()).isEqualTo("COMPLETED");
        assertThat(fourNext.currentNodeId()).isEqualTo("leader");
        assertThat(fourNext.history()).anyMatch(h -> h.eventType().equals("CONDITION_EVALUATED") && h.detail().path("result").asBoolean());
        assertThat(approve(fourNext, "college-leader").status()).isEqualTo("COMPLETED");
    }

    @Test void equipmentFiveThousandAndFiveThousandOneUseDifferentRoutes() {
        RuntimeViews.Instance low = start("DEMO_EQUIPMENT", equipment(5000));
        RuntimeViews.Instance high = start("DEMO_EQUIPMENT", equipment(5001));
        RuntimeViews.Instance lowOut = approve(low, "counselor");
        RuntimeViews.Instance highLeader = approve(high, "counselor");
        assertThat(lowOut.currentNodeId()).isEqualTo("out");
        assertThat(highLeader.currentNodeId()).isEqualTo("leader");
        assertThat(approveByAssignee(highLeader).currentNodeId()).isEqualTo("out");
        assertThat(completeAction(completeAction(lowOut, "lab-admin"), "lab-admin").status()).isEqualTo("COMPLETED");
        assertThat(completeAction(completeAction(highLeader, "lab-admin"), "lab-admin").status()).isEqualTo("COMPLETED");
    }

    @Test void activityHundredOneAndExternalParticipantEnterSingleSafetyTask() {
        RuntimeViews.Instance normal = start("DEMO_ACTIVITY", activity(100, "false"));
        RuntimeViews.Instance count = start("DEMO_ACTIVITY", activity(101, "false"));
        RuntimeViews.Instance external = start("DEMO_ACTIVITY", activity(50, "true"));
        assertThat(approve(normal, "counselor").currentNodeId()).isEqualTo("venue");
        RuntimeViews.Instance safetyByCount = approve(count, "counselor");
        RuntimeViews.Instance safetyByExternal = approve(external, "counselor");
        assertThat(safetyByCount.currentNodeId()).isEqualTo("safety");
        assertThat(safetyByExternal.currentNodeId()).isEqualTo("safety");
        assertThat(tasks.selectList(new LambdaQueryWrapper<TaskInstance>().eq(TaskInstance::getProcessInstanceId, safetyByCount.id()).eq(TaskInstance::getNodeId,"safety"))).hasSize(1);
        assertThat(tasks.selectList(new LambdaQueryWrapper<TaskInstance>().eq(TaskInstance::getProcessInstanceId, safetyByExternal.id()).eq(TaskInstance::getNodeId,"safety"))).hasSize(1);
    }

    private RuntimeViews.Instance start(String code, Map<String,Object> values) {
        Long id=jdbc.queryForObject("SELECT id FROM workflow_definition WHERE code=? AND status='PUBLISHED'",Long.class,code);
        Map<String,com.fasterxml.jackson.databind.JsonNode> data=values.entrySet().stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey,e->json.valueToTree(e.getValue())));
        return runtime.start(id,new RuntimeRequests.Start(data),actor("student"));
    }
    private RuntimeViews.Instance approve(RuntimeViews.Instance i,String username){TaskInstance t=pending(i.id());return runtime.handleTask(t.getId(),new RuntimeRequests.HandleTask(TaskAction.APPROVE,"demo"),actor(username));}
    private RuntimeViews.Instance approveByAssignee(RuntimeViews.Instance i){TaskInstance t=pending(i.id());return runtime.handleTask(t.getId(),new RuntimeRequests.HandleTask(TaskAction.APPROVE,"demo"),actorId(t.getAssigneeUserId()));}
    private RuntimeViews.Instance completeAction(RuntimeViews.Instance i,String username){TaskInstance t=pending(i.id());return runtime.handleTask(t.getId(),new RuntimeRequests.HandleTask(TaskAction.COMPLETE,"demo"),actor(username));}
    private TaskInstance pending(Long id){return tasks.selectList(new LambdaQueryWrapper<TaskInstance>().eq(TaskInstance::getProcessInstanceId,id).eq(TaskInstance::getStatus,"PENDING")).stream().findFirst().orElseThrow();}
    private AuthenticatedUser actor(String u){Long id=jdbc.queryForObject("SELECT id FROM identity_user WHERE username=?",Long.class,u);return new AuthenticatedUser(id,u,u,u,true,List.of(),List.of("workflow:apply","workflow:task:handle","workflow:instance:read"));}
    private AuthenticatedUser actorId(Long id){String u=jdbc.queryForObject("SELECT username FROM identity_user WHERE id=?",String.class,id);return new AuthenticatedUser(id,u,u,u,true,List.of(),List.of("workflow:apply","workflow:task:handle","workflow:instance:read"));}
    private Map<String,Object> equipment(int value){return Map.of("deviceName","Microscope","deviceCode","EQ-1","deviceValue",value,"borrowReason","test","borrowTime","2026-07-24T09:00:00+08:00","expectedReturnTime","2026-07-25T18:00:00+08:00");}
    private Map<String,Object> activity(int count,String external){return Map.of("activityName","Demo","participantCount",count,"venue","Room 1","startTime","2026-07-24T09:00:00+08:00","endTime","2026-07-24T18:00:00+08:00","externalParticipants",external);}
}
