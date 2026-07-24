package com.campusworkflow.ai.api;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;

public final class AiTestViews {
    private AiTestViews() {}
    public record Case(long id,String caseKey,String name,JsonNode inputData,String expectedTerminal,String source,boolean required,String validationStatus) {}
    public record Suite(long id,long revisionId,String status,List<Case> cases) {}
    public record Result(long runId,long caseId,String status,JsonNode actualPath,JsonNode conditions,JsonNode failure) {}
    public record Run(long id,String status,JsonNode coverage,List<Result> results) {}
}
