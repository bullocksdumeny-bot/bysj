package com.campusworkflow.workflowruntime.api;
import com.fasterxml.jackson.databind.JsonNode; import jakarta.validation.constraints.NotNull; import java.time.LocalDateTime; import java.util.Map;
public final class SimulationRequests { private SimulationRequests(){}
 public record Run(@NotNull com.campusworkflow.workflowdesign.dsl.ProcessDsl dsl,@NotNull Map<String,JsonNode> formData,@NotNull Map<String,String> decisions,LocalDateTime simulatedAt){}
 public record Regression(@NotNull Long definitionId,@NotNull Long fromVersionId,@NotNull Long toVersionId){}
 public record SaveCase(@NotNull Long processDefinitionId,@NotNull Long processVersionId,@NotNull Map<String,JsonNode> formData,@NotNull Map<String,String> decisions,@NotNull java.util.List<String> expectedRoute,@NotNull String expectedStatus,@NotNull String source){}
}
