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
        try { JsonNode output = mapper.readTree("{\"requirementSummary\":\"Fake draft\",\"extractedFacts\":[],\"assumptions\":[],\"clarificationQuestions\":[],\"unresolvedItems\":[],\"formDraft\":null,\"processDraft\":null}");
            return new AiModelResult(output, "fake", "v1", (System.nanoTime()-start)/1_000_000, 0, 0);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
