package com.campusworkflow.workflowruntime.application;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.DriverManager;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "RUN_EXTERNAL_INTEGRATION", matches = "true")
class EmptyDatabaseMigrationIntegrationTest {
    @Test
    void migratesEmptyDatabaseThroughSubmissionRounds() throws Exception {
        String database = "stage61_empty_" + System.nanoTime();
        String host = System.getenv().getOrDefault("TEST_MYSQL_ADMIN_URL", "jdbc:mysql://localhost:3306/");
        String user = System.getenv().getOrDefault("TEST_MYSQL_ADMIN_USERNAME", "root");
        String password = System.getenv().getOrDefault("TEST_MYSQL_ADMIN_PASSWORD", "change-root-password");
        try {
            try (var connection = DriverManager.getConnection(host, user, password);
                 var statement = connection.createStatement()) {
                statement.execute("CREATE DATABASE `" + database + "` CHARACTER SET utf8mb4");
            }
            String url = host + database + "?useSSL=false&allowPublicKeyRetrieval=true";
            var result = Flyway.configure().dataSource(url, user, password)
                    .locations("classpath:db/migration").load().migrate();
            assertThat(result.migrationsExecuted).isEqualTo(11);
            try (var connection = DriverManager.getConnection(url, user, password);
                 var statement = connection.createStatement();
                 var rows = statement.executeQuery("""
                         SELECT COUNT(*) FROM information_schema.tables
                         WHERE table_schema = DATABASE()
                           AND table_name IN ('form_instance_revision','process_instance',
                                              'task_instance','transition_history')
                         """)) {
                rows.next();
                assertThat(rows.getInt(1)).isEqualTo(4);
            }
        } finally {
            try (var connection = DriverManager.getConnection(host, user, password);
                 var statement = connection.createStatement()) {
                statement.execute("DROP DATABASE IF EXISTS `" + database + "`");
            }
        }
    }
}
