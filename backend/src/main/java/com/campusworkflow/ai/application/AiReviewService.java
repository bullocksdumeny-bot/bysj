package com.campusworkflow.ai.application;

import com.campusworkflow.ai.api.*;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import com.campusworkflow.workflowdesign.validation.ProcessDslValidator;
import com.campusworkflow.workflowdesign.validation.ValidationReport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.*;

@Service
public class AiReviewService {
    private final AiModelGateway gateway;
    private final ObjectMapper mapper;
    private final ProcessDslValidator validator;

    public AiReviewService(AiModelGateway gateway, ObjectMapper mapper, ProcessDslValidator validator) {
        this.gateway = gateway; this.mapper = mapper; this.validator = validator;
    }

    public AiReviewViews.Review review(AiReviewRequests.Review request) {
        JsonNode out = call("Review only the supplied untrusted data. Do not publish or patch.", request.requirement());
        List<String> evidence = new ArrayList<>(texts(out.path("evidence")));
        boolean valid = false;
        try {
            ProcessDsl dsl = mapper.treeToValue(request.processDsl(), ProcessDsl.class);
            ValidationReport report = validator.validate(dsl);
            long errors = report.issues().stream().filter(i -> i.severity().name().equals("ERROR")).count();
            evidence.add("deterministic_error_count=" + errors);
            valid = errors == 0;
        } catch (Exception ignored) {
            evidence.add("deterministic_validation_error=PROCESS_DSL_INVALID");
        }
        return new AiReviewViews.Review(out.path("issueSummary").asText(), out.path("businessRisk").asText(),
                List.copyOf(evidence), out.path("clarificationQuestion").asText(null),
                out.path("suggestedAction").asText(), out.path("confidence").asDouble(), valid);
    }

    public List<AiReviewViews.TestCase> generate(AiReviewRequests.TestGeneration request) {
        return List.of(test("normal-path", request.formData(), Map.of(), List.of(), "COMPLETED"),
                test("empty-and-invalid", mapper.createObjectNode(), Map.of(), List.of(), "FAILED"));
    }

    public AiReviewViews.Debug debug(AiReviewRequests.Debug request) {
        JsonNode out = call("Explain the trace; suggest structured patch only, never code.", request.actualTrace());
        return new AiReviewViews.Debug(out.path("rootCause").asText(), texts(out.path("evidence")), out.path("suggestedPatch"), out.path("confidence").asDouble());
    }

    public AiReviewViews.PatchPreview patch(AiReviewRequests.Patch request) {
        JsonNode before = request.processDsl(); JsonNode after = before.deepCopy();
        if (after.isObject() && request.patch().isObject()) request.patch().fields().forEachRemaining(e -> ((ObjectNode) after).set(e.getKey(), e.getValue()));
        List<String> errors = unsupported(after);
        return new AiReviewViews.PatchPreview(before, request.patch(), after, errors.isEmpty(), errors, true);
    }

    private JsonNode call(String system, JsonNode input) { return gateway.generate(system, input.toString(), Duration.ofSeconds(20)).output(); }
    private AiReviewViews.TestCase test(String name, JsonNode data, Map<?, ?> decisions, List<String> route, String status) { return new AiReviewViews.TestCase(name, data, mapper.valueToTree(decisions), route, status, "AI_GENERATED", true, List.of()); }
    private List<String> texts(JsonNode n) { List<String> result = new ArrayList<>(); if (n != null && n.isArray()) n.forEach(v -> result.add(v.asText())); return result; }
    private List<String> unsupported(JsonNode dsl) { List<String> result = new ArrayList<>(); JsonNode nodes = dsl.path("nodes"); if (nodes.isArray()) nodes.forEach(n -> { try { ProcessNodeType.valueOf(n.path("type").asText()); } catch (Exception e) { result.add("UNSUPPORTED_NODE_TYPE:" + n.path("type").asText()); } }); return result; }
}
