package com.campusworkflow.demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles({"test","demo"})
@EnabledIfEnvironmentVariable(named="RUN_EXTERNAL_INTEGRATION",matches="true")
class DemoWorkflowApiMySqlIntegrationTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate jdbc;
    @Test void studentCanLoginListSchemaAndStartEquipment() throws Exception {
        String password=System.getenv("DEMO_PASSWORD");
        String login=mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(json.writeValueAsString(java.util.Map.of("username","student","password",password)))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode loginJson=json.readTree(login); String token=loginJson.path("data").path("accessToken").asText(); assertThat(token).isNotBlank();
        var processes=json.readTree(mvc.perform(get("/api/v1/runtime/processes").header("Authorization","Bearer "+token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(processes.toString()).contains("DEMO_LEAVE","DEMO_EQUIPMENT","DEMO_ACTIVITY"); JsonNode equipment=null; for(JsonNode p:processes) if("DEMO_EQUIPMENT".equals(p.path("code").asText())) equipment=p; assertThat(equipment).isNotNull(); assertThat(equipment.path("formSchema").path("fields").toString()).contains("deviceValue","borrowTime");
        long definition=equipment.path("definitionId").asLong(); String body=json.writeValueAsString(java.util.Map.of("data",java.util.Map.of("deviceName","Microscope","deviceCode","EQ-API","deviceValue",5001,"borrowReason","API acceptance","borrowTime","2026-07-24T09:00:00+08:00","expectedReturnTime","2026-07-25T18:00:00+08:00")));
        JsonNode started=json.readTree(mvc.perform(post("/api/v1/runtime/processes/"+definition+"/instances").header("Authorization","Bearer "+token).contentType("application/json").content(body)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data"); assertThat(started.path("processVersionId").asLong()).isEqualTo(equipment.path("processVersionId").asLong()); assertThat(started.path("currentNodeId").asText()).isEqualTo("teacher");
        mvc.perform(get("/api/v1/runtime/instances/"+started.path("id").asLong()).header("Authorization","Bearer "+token)).andExpect(status().isOk());
    }
    @Test void unauthorizedAndInvalidRequestsAreRejected() throws Exception {
        mvc.perform(get("/api/v1/runtime/processes")).andExpect(status().isUnauthorized()); String password=System.getenv("DEMO_PASSWORD"); String login=mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(json.writeValueAsString(java.util.Map.of("username","student","password",password)))).andReturn().getResponse().getContentAsString(); String token=json.readTree(login).path("data").path("accessToken").asText(); mvc.perform(post("/api/v1/runtime/processes/999999/instances").header("Authorization","Bearer "+token).contentType("application/json").content("{\"data\":{}}" )).andExpect(status().is4xxClientError());
    }
    @Test void multiRoleHttpChainAndObjectAuthorization() throws Exception {
        String student=login("student"), teacher=login("counselor"), leader=login("lab-leader"), admin=login("lab-admin"), other=login("student2");
        JsonNode processes=json.readTree(mvc.perform(get("/api/v1/runtime/processes").header("Authorization","Bearer "+student)).andReturn().getResponse().getContentAsString()).path("data"); long definition=0; for(JsonNode p:processes) if("DEMO_EQUIPMENT".equals(p.path("code").asText())) definition=p.path("definitionId").asLong();
        String body=json.writeValueAsString(java.util.Map.of("data",java.util.Map.of("deviceName","Microscope","deviceCode","EQ-HTTP","deviceValue",5001,"borrowReason","HTTP chain","borrowTime","2026-07-24T09:00:00+08:00","expectedReturnTime","2026-07-25T18:00:00+08:00")));
        JsonNode instance=json.readTree(mvc.perform(post("/api/v1/runtime/processes/"+definition+"/instances").header("Authorization","Bearer "+student).contentType("application/json").content(body)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data"); long instanceId=instance.path("id").asLong();
        JsonNode teacherTask=taskFor(teacher,instanceId); assertThat(teacherTask.path("nodeType").asText()).isEqualTo("APPROVAL"); assertThat(teacherTask.path("assigneeUserId").asLong()).isEqualTo(userId("counselor")); assertThat(roleCode("counselor")).isEqualTo("COUNSELOR"); mvc.perform(post("/api/v1/runtime/tasks/"+teacherTask.path("id").asLong()+"/handle").header("Authorization","Bearer "+student).contentType("application/json").content("{\"action\":\"APPROVE\",\"comment\":\"no\"}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/runtime/tasks/"+teacherTask.path("id").asLong()+"/handle").header("Authorization","Bearer "+teacher).contentType("application/json").content("{\"action\":\"APPROVE\",\"comment\":\"ok\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/runtime/tasks/"+teacherTask.path("id").asLong()+"/handle").header("Authorization","Bearer "+teacher).contentType("application/json").content("{\"action\":\"APPROVE\",\"comment\":\"duplicate\"}")).andExpect(status().isConflict());
        JsonNode leaderTask=taskFor(leader,instanceId); assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_instance WHERE process_instance_id=? AND node_id='leader' AND status='PENDING'",Integer.class,instanceId)).isEqualTo(1); assertThat(leaderTask.path("nodeType").asText()).isEqualTo("APPROVAL"); assertThat(leaderTask.path("assigneeUserId").asLong()).isEqualTo(userId("lab-leader")); assertThat(roleCode("lab-leader")).isEqualTo("LAB_LEADER"); mvc.perform(post("/api/v1/runtime/tasks/"+leaderTask.path("id").asLong()+"/handle").header("Authorization","Bearer "+leader).contentType("application/json").content("{\"action\":\"APPROVE\",\"comment\":\"ok\"}")).andExpect(status().isOk());
        JsonNode checkout=taskFor(admin,instanceId); assertThat(checkout.path("nodeType").asText()).isEqualTo("ACTION"); assertThat(checkout.path("assigneeUserId").asLong()).isEqualTo(userId("lab-admin")); mvc.perform(post("/api/v1/runtime/tasks/"+checkout.path("id").asLong()+"/handle").header("Authorization","Bearer "+admin).contentType("application/json").content("{\"action\":\"COMPLETE\",\"comment\":\"out\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/runtime/tasks/"+checkout.path("id").asLong()+"/handle").header("Authorization","Bearer "+admin).contentType("application/json").content("{\"action\":\"COMPLETE\",\"comment\":\"duplicate\"}")).andExpect(status().isConflict());
        JsonNode returned=taskFor(admin,instanceId); assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_instance WHERE process_instance_id=? AND node_id='return' AND status='PENDING'",Integer.class,instanceId)).isEqualTo(1); assertThat(returned.path("nodeType").asText()).isEqualTo("ACTION"); mvc.perform(post("/api/v1/runtime/tasks/"+returned.path("id").asLong()+"/handle").header("Authorization","Bearer "+admin).contentType("application/json").content("{\"action\":\"COMPLETE\",\"comment\":\"return\"}")).andExpect(status().isOk());
        JsonNode finalInstance=json.readTree(mvc.perform(get("/api/v1/runtime/instances/"+instanceId).header("Authorization","Bearer "+student)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data"); assertThat(finalInstance.path("status").asText()).isEqualTo("COMPLETED"); assertThat(finalInstance.path("history").size()).isGreaterThan(5);
        mvc.perform(get("/api/v1/runtime/instances/"+instanceId).header("Authorization","Bearer "+other)).andExpect(status().is4xxClientError());
        mvc.perform(post("/api/v1/runtime/tasks/"+checkout.path("id").asLong()+"/handle").header("Authorization","Bearer "+admin).contentType("application/json").content("{\"action\":\"COMPLETE\",\"comment\":\"duplicate\"}")).andExpect(status().is4xxClientError());
    }
    private String login(String username) throws Exception {return json.readTree(mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(json.writeValueAsString(java.util.Map.of("username",username,"password",System.getenv("DEMO_PASSWORD"))))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("accessToken").asText();}
    private long userId(String username){return jdbc.queryForObject("SELECT id FROM identity_user WHERE username=?",Long.class,username);}
    private String roleCode(String username){return jdbc.queryForObject("SELECT r.code FROM identity_user u JOIN identity_user_role ur ON ur.user_id=u.id JOIN identity_role r ON r.id=ur.role_id WHERE u.username=? ORDER BY r.code LIMIT 1",String.class,username);}
    private JsonNode taskFor(String token,long instanceId) throws Exception {JsonNode all=json.readTree(mvc.perform(get("/api/v1/runtime/tasks/mine").header("Authorization","Bearer "+token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data"); for(JsonNode t:all) if(t.path("processInstanceId").asLong()==instanceId&&"PENDING".equals(t.path("status").asText())) return t; throw new AssertionError("No pending task for instance "+instanceId);}
}
