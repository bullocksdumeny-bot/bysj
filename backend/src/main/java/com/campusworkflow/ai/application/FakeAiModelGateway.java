package com.campusworkflow.ai.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile; import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import java.time.Duration;

@Component
@Primary
@Profile({"test","dev"})
public class FakeAiModelGateway implements AiModelGateway {
    private final ObjectMapper mapper;
    public FakeAiModelGateway(ObjectMapper mapper) { this.mapper = mapper; }
    @Override public AiModelResult generate(String systemPrompt, String userRequirement, Duration timeout) {
        long start = System.nanoTime();
        try {
            String scenario = System.getenv().getOrDefault("FAKE_AI_SCENARIO", "VALID_DRAFT");
            String questions = scenario.equals("NEEDS_CLARIFICATION") ? "[\"请明确较长请假天数阈值\"]" : "[]";
            String process = "{\"dslVersion\":\"1.0\",\"processKey\":\"AI_LEAVE_DRAFT\",\"name\":\"AI请假草稿\",\"formVersionId\":0,\"nodes\":[{\"id\":\"start\",\"type\":\"START\",\"name\":\"开始\",\"position\":{\"x\":0,\"y\":0}},{\"id\":\"gate\",\"type\":\"CONDITION\",\"name\":\"天数判断\",\"position\":{\"x\":200,\"y\":0}},{\"id\":\"short\",\"type\":\"END\",\"name\":\"短期结束\",\"position\":{\"x\":500,\"y\":-80}},{\"id\":\"long\",\"type\":\"END\",\"name\":\"长期结束\",\"position\":{\"x\":500,\"y\":80}}],\"edges\":[{\"id\":\"e1\",\"sourceNodeId\":\"start\",\"targetNodeId\":\"gate\"},{\"id\":\"e2\",\"sourceNodeId\":\"gate\",\"targetNodeId\":\"long\",\"condition\":{\"fieldKey\":\"leaveDays\",\"operator\":\"gt\",\"value\":3}},{\"id\":\"e3\",\"sourceNodeId\":\"gate\",\"targetNodeId\":\"short\",\"defaultBranch\":true}]}";
            String outputJson = "{\"requirementSummary\":\"Fake draft\",\"extractedFacts\":[],\"assumptions\":[],\"clarificationQuestions\":"+questions+",\"unresolvedItems\":[],\"formDraft\":{\"title\":\"校园事务申请\",\"description\":\"通用AI草稿\",\"fields\":[{\"stableKey\":\"reason\",\"label\":\"原因\",\"type\":\"TEXTAREA\",\"required\":true},{\"stableKey\":\"leaveDays\",\"label\":\"天数\",\"type\":\"NUMBER\",\"required\":true,\"min\":1,\"max\":30}]},\"processDraft\":"+process+"}";
            JsonNode output = mapper.readTree(outputJson);
            return new AiModelResult(output, "fake", "v1", (System.nanoTime()-start)/1_000_000, 0, 0);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
