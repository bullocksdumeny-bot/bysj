package com.campusworkflow.workflowruntime.api;
import com.fasterxml.jackson.databind.JsonNode; import java.time.LocalDateTime; import java.util.List; import java.util.Map;
public final class SimulationViews { private SimulationViews(){}
 public record ConditionFact(String edgeId,String fieldKey,JsonNode actualValue,JsonNode comparisonValue,String operator,boolean result){}
 public record Run(List<String> nodes,List<String> edges,List<ConditionFact> conditions,String finalStatus,String failureCode,String failureMessage,Map<String,Integer> nodeCoverage,Map<String,Integer> edgeCoverage,Map<String,Integer> branchCoverage,Map<String,Integer> terminalCoverage){}
 public record RegressionCase(Long id,String result,String firstRouteDifference,List<ConditionFact> expectedFacts,List<ConditionFact> actualFacts,String expectedStatus,String actualStatus){}
 public record Regression(List<RegressionCase> cases,int total,int passed,int failed){}
 public record BoundaryCase(String name,Map<String,JsonNode> data){}
}
