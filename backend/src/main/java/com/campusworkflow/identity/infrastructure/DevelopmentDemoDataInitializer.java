package com.campusworkflow.identity.infrastructure;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Legacy implementation retained for source compatibility; demo bootstrap uses DemoWorkflowDataInitializer. */
@Deprecated
public class DevelopmentDemoDataInitializer implements ApplicationRunner {
    private static final String DEVELOPMENT_PASSWORD = System.getenv("DEMO_PASSWORD");

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    public DevelopmentDemoDataInitializer(JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (DEVELOPMENT_PASSWORD == null || DEVELOPMENT_PASSWORD.isBlank()) {
            return;
        }
        createUserWithRole("admin", "系统管理员", "SYSTEM_ADMIN");
        createUserWithRole("leader", "计算机学院负责人", "DEPARTMENT_LEADER");
        createUserWithRole("student", "演示学生", "STUDENT");

        jdbcTemplate.update("""
                INSERT INTO identity_department(code, name, leader_user_id, enabled)
                SELECT 'CS', '计算机学院', u.id, TRUE
                FROM identity_user u
                WHERE u.username = 'leader'
                  AND NOT EXISTS (SELECT 1 FROM identity_department WHERE code = 'CS')
                """);
        jdbcTemplate.update("""
                INSERT INTO identity_user_department(user_id, department_id, primary_department)
                SELECT u.id, d.id, TRUE
                FROM identity_user u CROSS JOIN identity_department d
                WHERE u.username = 'student' AND d.code = 'CS'
                  AND NOT EXISTS (
                    SELECT 1 FROM identity_user_department ud
                    WHERE ud.user_id = u.id AND ud.department_id = d.id
                  )
                """);
    }

    private void createUserWithRole(String username, String displayName, String roleCode) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM identity_user WHERE username = ?", Integer.class, username);
        if (count != null && count == 0) {
            jdbcTemplate.update("""
                    INSERT INTO identity_user(username, password_hash, display_name, enabled)
                    VALUES(?, ?, ?, TRUE)
                    """, username, passwordEncoder.encode(DEVELOPMENT_PASSWORD), displayName);
        }
        jdbcTemplate.update("""
                INSERT INTO identity_user_role(user_id, role_id)
                SELECT u.id, r.id FROM identity_user u CROSS JOIN identity_role r
                WHERE u.username = ? AND r.code = ?
                  AND NOT EXISTS (
                    SELECT 1 FROM identity_user_role ur
                    WHERE ur.user_id = u.id AND ur.role_id = r.id
                  )
                """, username, roleCode);
    }
}
