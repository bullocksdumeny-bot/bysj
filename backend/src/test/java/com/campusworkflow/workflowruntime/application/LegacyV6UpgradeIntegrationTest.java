package com.campusworkflow.workflowruntime.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowruntime.api.RuntimeRequests;
import com.campusworkflow.workflowruntime.domain.TaskAction;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "RUN_EXTERNAL_INTEGRATION", matches = "true")
class LegacyV6UpgradeIntegrationTest {
    private static final String DATABASE = "stage61_upgrade_" + System.nanoTime();
    private static final String HOST_URL = System.getenv().getOrDefault(
            "TEST_MYSQL_ADMIN_URL", "jdbc:mysql://localhost:3306/");
    private static final String ROOT_USER = System.getenv().getOrDefault("TEST_MYSQL_ADMIN_USERNAME", "root");
    private static final String ROOT_PASSWORD = System.getenv().getOrDefault(
            "TEST_MYSQL_ADMIN_PASSWORD", "change-root-password");
    private static final String DATABASE_URL = HOST_URL + DATABASE
            + "?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
            + "&allowPublicKeyRetrieval=true&useSSL=false";
    private static long userId;
    private static long processInstanceId;
    private static long taskId;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        prepareV6Database();
        registry.add("spring.datasource.url", () -> DATABASE_URL);
        registry.add("spring.datasource.username", () -> ROOT_USER);
        registry.add("spring.datasource.password", () -> ROOT_PASSWORD);
        registry.add("security.jwt.secret", () -> "legacy-upgrade-test-secret-at-least-32-bytes");
        registry.add("management.health.redis.enabled", () -> "false");
    }

    @Autowired WorkflowRuntimeService service;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;

    @Test
    void migratesLegacySnapshotsToRevisionOneAndInstanceContinues() throws Exception {
        Long revisionId = jdbc.queryForObject(
                "SELECT current_revision_id FROM form_instance WHERE id=1", Long.class);
        Long processRevisionId = jdbc.queryForObject(
                "SELECT current_form_revision_id FROM process_instance WHERE id=?",
                Long.class, processInstanceId);
        Integer round = jdbc.queryForObject(
                "SELECT current_round FROM process_instance WHERE id=?", Integer.class, processInstanceId);
        String revisionData = jdbc.queryForObject(
                "SELECT data_json FROM form_instance_revision WHERE id=?", String.class, revisionId);

        assertThat(processRevisionId).isEqualTo(revisionId);
        assertThat(round).isEqualTo(1);
        assertThat(objectMapper.readTree(revisionData).path("days").asInt()).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT round_number FROM task_instance WHERE id=?",
                Integer.class, taskId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=? AND table_name='form_instance' AND column_name='data_json'",
                Integer.class, DATABASE)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=? AND table_name='process_instance' AND column_name='form_data_json'",
                Integer.class, DATABASE)).isZero();

        AuthenticatedUser actor = new AuthenticatedUser(userId, "legacy", "", "Legacy", true,
                List.of(), List.of("workflow:instance:read", "workflow:task:handle"));
        assertThat(service.get(processInstanceId, actor).formRevisions()).hasSize(1);
        assertThat(service.handleTask(taskId,
                new RuntimeRequests.HandleTask(TaskAction.APPROVE, "migrated"), actor).status())
                .isEqualTo("COMPLETED");
    }

    private static void prepareV6Database() {
        try (Connection admin = DriverManager.getConnection(HOST_URL, ROOT_USER, ROOT_PASSWORD);
             Statement statement = admin.createStatement()) {
            statement.execute("CREATE DATABASE `" + DATABASE + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create isolated V6 upgrade database", exception);
        }
        Flyway.configure().dataSource(DATABASE_URL, ROOT_USER, ROOT_PASSWORD)
                .locations("classpath:db/migration").target("6").load().migrate();
        try (Connection connection = DriverManager.getConnection(DATABASE_URL, ROOT_USER, ROOT_PASSWORD);
             Statement sql = connection.createStatement()) {
            sql.executeUpdate("INSERT INTO identity_user(username,password_hash,display_name,enabled) "
                    + "VALUES ('legacy','unused','Legacy',TRUE)", Statement.RETURN_GENERATED_KEYS);
            try (var keys = sql.getGeneratedKeys()) { keys.next(); userId = keys.getLong(1); }
            sql.executeUpdate("INSERT INTO form_definition(code,name,status,created_by,version) "
                    + "VALUES ('LEGACY_FORM','Legacy form','PUBLISHED'," + userId + ",0)");
            long formDefinitionId = scalar(sql, "SELECT MAX(id) FROM form_definition");
            String schema = """
                    {"title":"Legacy","description":null,"fields":[
                      {"stableKey":"days","label":"Days","type":"NUMBER","required":true,
                       "options":[],"min":1,"max":30,"sensitive":false,"masked":false,
                       "exportable":true,"allowedFileTypes":[]}
                    ]}
                    """;
            sql.executeUpdate("INSERT INTO form_version(form_definition_id,version_no,status,schema_json,"
                    + "created_by,published_by,published_at) VALUES (" + formDefinitionId
                    + ",1,'PUBLISHED',CAST('" + escape(schema) + "' AS JSON)," + userId + "," + userId
                    + ",CURRENT_TIMESTAMP(6))");
            long formVersionId = scalar(sql, "SELECT MAX(id) FROM form_version");
            sql.executeUpdate("UPDATE form_definition SET active_version_id=" + formVersionId
                    + " WHERE id=" + formDefinitionId);
            String dsl = """
                    {"dslVersion":"1.0","processKey":"LEGACY_PROCESS","name":"Legacy process",
                     "formVersionId":%d,
                     "nodes":[
                       {"id":"start","type":"START","name":"Start","position":{"x":0,"y":0}},
                       {"id":"approval","type":"APPROVAL","name":"Approval","position":{"x":1,"y":1},
                        "assigneeRule":{"type":"SPECIFIED_USER","value":"%d"}},
                       {"id":"end","type":"END","name":"End","position":{"x":2,"y":2}}
                     ],
                     "edges":[
                       {"id":"e1","sourceNodeId":"start","targetNodeId":"approval","defaultBranch":false},
                       {"id":"e2","sourceNodeId":"approval","targetNodeId":"end","defaultBranch":false}
                     ]}
                    """.formatted(formVersionId, userId);
            sql.executeUpdate("INSERT INTO workflow_definition(code,name,form_version_id,status,dsl_json,"
                    + "created_by,updated_by,version,published_by,published_at,warnings_confirmed) VALUES "
                    + "('LEGACY_PROCESS','Legacy process'," + formVersionId + ",'PUBLISHED',CAST('"
                    + escape(dsl) + "' AS JSON)," + userId + "," + userId + ",0," + userId
                    + ",CURRENT_TIMESTAMP(6),FALSE)");
            long definitionId = scalar(sql, "SELECT MAX(id) FROM workflow_definition");
            sql.executeUpdate("INSERT INTO process_version(process_definition_id,version_no,form_version_id,"
                    + "dsl_json,published_by,warnings_confirmed) VALUES (" + definitionId + ",1,"
                    + formVersionId + ",CAST('" + escape(dsl) + "' AS JSON)," + userId + ",FALSE)");
            long processVersionId = scalar(sql, "SELECT MAX(id) FROM process_version");
            sql.executeUpdate("UPDATE workflow_definition SET active_version_id=" + processVersionId
                    + " WHERE id=" + definitionId);
            sql.executeUpdate("INSERT INTO form_instance(form_definition_id,form_version_id,applicant_user_id,"
                    + "data_json) VALUES (" + formDefinitionId + "," + formVersionId + "," + userId
                    + ",CAST('{\"days\":5}' AS JSON))");
            long formInstanceId = scalar(sql, "SELECT MAX(id) FROM form_instance");
            sql.executeUpdate("INSERT INTO process_instance(process_definition_id,process_version_id,"
                    + "form_instance_id,form_version_id,applicant_user_id,status,current_node_id,form_data_json,version)"
                    + " VALUES (" + definitionId + "," + processVersionId + "," + formInstanceId + ","
                    + formVersionId + "," + userId + ",'RUNNING','approval',CAST('{\"days\":5}' AS JSON),0)");
            processInstanceId = scalar(sql, "SELECT MAX(id) FROM process_instance");
            sql.executeUpdate("INSERT INTO task_instance(process_instance_id,node_id,node_name,node_type,"
                    + "assignee_user_id,status,version) VALUES (" + processInstanceId
                    + ",'approval','Approval','APPROVAL'," + userId + ",'PENDING',0)");
            taskId = scalar(sql, "SELECT MAX(id) FROM task_instance");
            sql.executeUpdate("INSERT INTO transition_history(process_instance_id,event_type,to_node_id,"
                    + "actor_user_id,detail_json) VALUES (" + processInstanceId
                    + ",'TASK_CREATED','approval'," + userId + ",JSON_OBJECT())");
        } catch (Exception exception) {
            throw new IllegalStateException("Could not seed V6 legacy data", exception);
        }
    }

    private static long scalar(Statement statement, String query) throws Exception {
        try (var result = statement.executeQuery(query)) {
            result.next();
            return result.getLong(1);
        }
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("'", "''")
                .replace("\r", "").replace("\n", "");
    }

    @AfterAll
    static void dropDatabase() {
        try (Connection admin = DriverManager.getConnection(HOST_URL, ROOT_USER, ROOT_PASSWORD);
             Statement statement = admin.createStatement()) {
            statement.execute("DROP DATABASE IF EXISTS `" + DATABASE + "`");
        } catch (Exception ignored) {
            // Isolated test database cleanup is best effort.
        }
    }
}
