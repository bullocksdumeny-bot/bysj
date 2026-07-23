package com.campusworkflow.demo;

import com.campusworkflow.form.application.FormSchemaCodec;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.form.validation.FormSchemaValidator;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.validation.ProcessDslValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

/** Single transactional demo fixture bootstrap. */
@Service
public class DemoWorkflowDataInitializer {
    private final JdbcTemplate jdbc; private final PasswordEncoder encoder; private final ObjectMapper mapper;
    private final FormSchemaCodec formCodec; private final FormSchemaValidator formValidator; private final ProcessDslValidator processValidator;
    public DemoWorkflowDataInitializer(JdbcTemplate jdbc, PasswordEncoder encoder, ObjectMapper mapper, FormSchemaCodec formCodec, FormSchemaValidator formValidator, ProcessDslValidator processValidator) {
        this.jdbc=jdbc; this.encoder=encoder; this.mapper=mapper; this.formCodec=formCodec; this.formValidator=formValidator; this.processValidator=processValidator;
    }
    @Transactional
    public void bootstrap(String password) {
        if (password == null || password.isBlank()) throw new IllegalStateException("DEMO_PASSWORD is required");
        ensureUsers(password);
        Map<String,Long> forms = Map.of("DEMO_LEAVE", form("DEMO_LEAVE","demo/leave/form.json"), "DEMO_EQUIPMENT", form("DEMO_EQUIPMENT","demo/equipment/form.json"), "DEMO_ACTIVITY", form("DEMO_ACTIVITY","demo/activity/form.json"));
        process("DEMO_LEAVE", "demo/leave/process.json", forms.get("DEMO_LEAVE"));
        process("DEMO_EQUIPMENT", "demo/equipment/process.json", forms.get("DEMO_EQUIPMENT"));
        process("DEMO_ACTIVITY", "demo/activity/process.json", forms.get("DEMO_ACTIVITY"));
    }
    private void ensureUsers(String password) {
        jdbc.update("INSERT INTO identity_role(code,name,description,built_in,enabled) SELECT 'LAB_LEADER','Lab leader','Demo laboratory leader',FALSE,TRUE WHERE NOT EXISTS (SELECT 1 FROM identity_role WHERE code='LAB_LEADER')");
        jdbc.update("INSERT INTO identity_role_permission(role_id,permission_id) SELECT r.id,p.id FROM identity_role r JOIN identity_permission p ON p.code IN ('workflow:task:handle','workflow:instance:read') WHERE r.code='LAB_LEADER' AND NOT EXISTS (SELECT 1 FROM identity_role_permission x WHERE x.role_id=r.id AND x.permission_id=p.id)");
        String[][] users={{"designer","PROCESS_DESIGNER"},{"reviewer","PROCESS_REVIEWER"},{"student","STUDENT"},{"student2","STUDENT"},{"counselor","COUNSELOR"},{"college-leader","DEPARTMENT_LEADER"},{"lab-leader","LAB_LEADER"},{"lab-admin","LAB_ADMIN"},{"safety-reviewer","PROCESS_REVIEWER"},{"venue-admin","LAB_ADMIN"},{"faculty-advisor","COUNSELOR"}};
        for(String[] u:users){jdbc.update("INSERT INTO identity_user(username,password_hash,display_name,enabled) SELECT ?,?,?,TRUE WHERE NOT EXISTS(SELECT 1 FROM identity_user WHERE username=?)",u[0],encoder.encode(password),u[0],u[0]); jdbc.update("INSERT INTO identity_user_role(user_id,role_id) SELECT u.id,r.id FROM identity_user u JOIN identity_role r ON r.code=? WHERE u.username=? AND NOT EXISTS(SELECT 1 FROM identity_user_role x WHERE x.user_id=u.id AND x.role_id=r.id)",u[1],u[0]);}
    }
    private FormSchema readForm(String path){try{FormSchema s=mapper.readValue(getClass().getClassLoader().getResourceAsStream(path),FormSchema.class); formValidator.validate(s); return s;}catch(IOException|RuntimeException e){throw new IllegalStateException("Invalid demo fixture "+path,e);}}
    private long form(String code,String path){FormSchema schema=readForm(path); String json=formCodec.write(schema); String sum=sha(json); Long id=one("SELECT id FROM form_definition WHERE code=?",Long.class,code); Long actor=one("SELECT id FROM identity_user WHERE username='designer'",Long.class); if(id==null){jdbc.update("INSERT INTO form_definition(code,name,description,status,created_by,version) VALUES(?,?,?,'PUBLISHED',?,0)",code,schema.title(),schema.description(),actor); id=one("SELECT id FROM form_definition WHERE code=?",Long.class,code);} Long active=one("SELECT active_version_id FROM form_definition WHERE id=?",Long.class,id); String activeSum=active==null?null:one("SELECT SHA2(schema_json,256) FROM form_version WHERE id=?",String.class,active); if(active==null||!sum.equalsIgnoreCase(activeSum)){Integer n=jdbc.queryForObject("SELECT COALESCE(MAX(version_no),0)+1 FROM form_version WHERE form_definition_id=?",Integer.class,id); jdbc.update("INSERT INTO form_version(form_definition_id,version_no,status,schema_json,created_by,published_by,published_at) VALUES(?,?, 'PUBLISHED',?,?,?,CURRENT_TIMESTAMP(6))",id,n,json,actor,actor); Long v=one("SELECT id FROM form_version WHERE form_definition_id=? AND version_no=?",Long.class,id,n); jdbc.update("UPDATE form_definition SET active_version_id=?,status='PUBLISHED' WHERE id=?",v,id); active=v;} return active;}
    private void process(String code,String path,long formVersionId){try{ProcessDsl raw=mapper.readValue(getClass().getClassLoader().getResourceAsStream(path),ProcessDsl.class); ProcessDsl dsl=new ProcessDsl(raw.dslVersion(),raw.processKey(),raw.name(),formVersionId,raw.nodes(),raw.edges()); if(processValidator.validate(dsl).errorCount()>0) throw new IllegalStateException("Invalid demo process "+code); String json=mapper.writeValueAsString(dsl); String sum=sha(json); Long def=one("SELECT id FROM workflow_definition WHERE code=?",Long.class,code); Long actor=one("SELECT id FROM identity_user WHERE username='designer'",Long.class); Long reviewer=one("SELECT id FROM identity_user WHERE username='reviewer'",Long.class); if(def==null){jdbc.update("INSERT INTO workflow_definition(code,name,description,form_version_id,status,dsl_json,created_by,updated_by,version,lifecycle_status) VALUES(?,?,?,?,'PUBLISHED',?,?,?,0,'PUBLISHED')",code,dsl.name(),dsl.name(),formVersionId,json,actor,actor);}else{jdbc.update("UPDATE workflow_definition SET form_version_id=?,dsl_json=?,status='PUBLISHED',lifecycle_status='PUBLISHED',updated_by=? WHERE id=?",formVersionId,json,actor,def);} def=one("SELECT id FROM workflow_definition WHERE code=?",Long.class,code); Long active=one("SELECT active_version_id FROM workflow_definition WHERE id=?",Long.class,def); String old=active==null?null:one("SELECT SHA2(dsl_json,256) FROM process_version WHERE id=?",String.class,active); if(active==null||!sum.equalsIgnoreCase(old)){Integer n=jdbc.queryForObject("SELECT COALESCE(MAX(version_no),0)+1 FROM process_version WHERE process_definition_id=?",Integer.class,def); jdbc.update("INSERT INTO process_version(process_definition_id,version_no,lifecycle_status,form_version_id,dsl_json,published_by,warnings_confirmed,created_by,reviewed_by,reviewed_at) VALUES(?,?, 'PUBLISHED',?,?,?,FALSE,?,?,CURRENT_TIMESTAMP(6))",def,n,formVersionId,json,reviewer,actor,reviewer); Long v=one("SELECT id FROM process_version WHERE process_definition_id=? AND version_no=?",Long.class,def,n); jdbc.update("UPDATE workflow_definition SET active_version_id=? WHERE id=?",v,def);}}catch(IOException|RuntimeException e){throw new IllegalStateException("Invalid demo process fixture "+path,e);}}
    private String sha(String s){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
    private <T> T one(String sql, Class<T> type, Object... args){return jdbc.query(sql,args,rs->rs.next()?rs.getObject(1,type):null);}
}
