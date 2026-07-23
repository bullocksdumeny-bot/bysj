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
}
