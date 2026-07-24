package com.campusworkflow.ai.application;

import com.campusworkflow.ai.api.AiTestViews;
import com.campusworkflow.workflowdesign.dsl.*;
import com.campusworkflow.workflowruntime.api.SimulationRequests;
import com.campusworkflow.workflowruntime.api.SimulationViews;
import com.campusworkflow.workflowruntime.application.SimulationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class AiTestSuiteService {
    private final JdbcTemplate jdbc; private final ObjectMapper mapper; private final SimulationService simulation;
    public AiTestSuiteService(JdbcTemplate jdbc,ObjectMapper mapper,SimulationService simulation){this.jdbc=jdbc;this.mapper=mapper;this.simulation=simulation;}

    @Transactional public AiTestViews.Suite generate(long sessionId,long revisionId){
        String dslJson=jdbc.queryForObject("SELECT process_draft_json FROM ai_workflow_revision WHERE id=? AND session_id=?",String.class,revisionId,sessionId);
        try{ProcessDsl dsl=mapper.readValue(dslJson,ProcessDsl.class);Long suiteId=jdbc.query("SELECT id FROM ai_test_suite WHERE revision_id=?",rs->rs.next()?rs.getLong(1):null,revisionId);if(suiteId!=null)return load(suiteId);
            jdbc.update("INSERT INTO ai_test_suite(session_id,revision_id,suite_version,status) VALUES(?,?,1,'READY')",sessionId,revisionId);suiteId=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
            Set<String> keys=new HashSet<>(); int count=0;
            for(ProcessEdge edge:dsl.safeEdges()) if(edge.condition()!=null && edge.condition().value().isNumber()){
                int threshold=edge.condition().value().asInt(); String field=edge.condition().fieldKey();
                for(int delta:new int[]{-1,0,1}){String key=field+"_"+(threshold+delta);if(!keys.add(key))continue;ObjectNode input=mapper.createObjectNode().put(field,threshold+delta);jdbc.update("INSERT INTO ai_test_case(suite_id,case_key,name,input_data_json,expected_terminal,source,enabled,required,validation_status) VALUES(?,?,?,?,?,'DETERMINISTIC',TRUE,TRUE,'VALID')",suiteId,key,key,input.toString(),"COMPLETED");count++;}}
            if(count==0){ObjectNode input=mapper.createObjectNode();jdbc.update("INSERT INTO ai_test_case(suite_id,case_key,name,input_data_json,expected_terminal,source,enabled,required,validation_status) VALUES(?,?,?,?,?,'DETERMINISTIC',TRUE,TRUE,'VALID')",suiteId,"default","Default path",input.toString(),"COMPLETED");}
            return load(suiteId);
        }catch(Exception e){throw new IllegalArgumentException("Invalid process draft for test suite",e);}
    }
    @Transactional public AiTestViews.Run run(long suiteId){
        Long revision=jdbc.queryForObject("SELECT revision_id FROM ai_test_suite WHERE id=?",Long.class,suiteId);String dslJson=jdbc.queryForObject("SELECT process_draft_json FROM ai_workflow_revision WHERE id=?",String.class,revision);
        try{ProcessDsl dsl=mapper.readValue(dslJson,ProcessDsl.class);jdbc.update("INSERT INTO ai_test_run(suite_id,revision_id,run_type,status) VALUES(?,?, 'INITIAL','RUNNING')",suiteId,revision);Long runId=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);List<AiTestViews.Result> results=new ArrayList<>();Map<String,Integer> coverage=new HashMap<>();for(Map<String,Object> row:jdbc.queryForList("SELECT id,input_data_json FROM ai_test_case WHERE suite_id=? AND enabled=TRUE ORDER BY id",suiteId)){long caseId=((Number)row.get("id")).longValue();Map<String,JsonNode> data=new HashMap<>();JsonNode input=mapper.readTree((String)row.get("input_data_json"));input.fields().forEachRemaining(e->data.put(e.getKey(),e.getValue()));SimulationViews.Run sim=simulation.run(new SimulationRequests.Run(dsl,data,Map.of(),null));String status="COMPLETED".equals(sim.finalStatus())?"PASSED":"FAILED";jdbc.update("INSERT INTO ai_test_result(run_id,case_id,status,actual_path_json,condition_facts_json,failure_json,duration_ms) VALUES(?,?,?,?,?,?,?)",runId,caseId,status,mapper.writeValueAsString(sim.nodes()),mapper.writeValueAsString(sim.conditions()),sim.failureCode(),0);sim.nodeCoverage().forEach((k,v)->coverage.merge(k,v,Integer::sum));results.add(new AiTestViews.Result(runId,caseId,status,mapper.valueToTree(sim.nodes()),mapper.valueToTree(sim.conditions()),sim.failureCode()==null?null:mapper.valueToTree(Map.of("code",sim.failureCode()))));}String finalStatus=results.stream().allMatch(r->"PASSED".equals(r.status()))?"PASSED":"FAILED";jdbc.update("UPDATE ai_test_run SET status=?,coverage_json=?,finished_at=CURRENT_TIMESTAMP WHERE id=?",finalStatus,mapper.writeValueAsString(coverage),runId);if("PASSED".equals(finalStatus)){Long session=jdbc.queryForObject("SELECT session_id FROM ai_test_suite WHERE id=?",Long.class,suiteId);jdbc.update("UPDATE ai_workflow_session SET status='REGRESSION_PASSED',version=version+1 WHERE id=? AND status IN ('DRAFT_GENERATED','REGRESSION_PENDING')",session);}return new AiTestViews.Run(runId,finalStatus,mapper.valueToTree(coverage),results);}catch(Exception e){throw new IllegalArgumentException("Test suite execution failed",e);}
    }
    public AiTestViews.Suite load(long id){List<AiTestViews.Case> cases=jdbc.query("SELECT id,case_key,name,input_data_json,expected_terminal,source,required,validation_status FROM ai_test_case WHERE suite_id=? ORDER BY id",(rs,n)->{try{return new AiTestViews.Case(rs.getLong(1),rs.getString(2),rs.getString(3),mapper.readTree(rs.getString(4)),rs.getString(5),rs.getString(6),rs.getBoolean(7),rs.getString(8));}catch(Exception e){throw new IllegalStateException(e);}},id);Long rev=jdbc.queryForObject("SELECT revision_id FROM ai_test_suite WHERE id=?",Long.class,id);String status=jdbc.queryForObject("SELECT status FROM ai_test_suite WHERE id=?",String.class,id);return new AiTestViews.Suite(id,rev,status,cases);}
}
