package com.campusworkflow.ai.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.form.schema.FieldType;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** Explicit-cost business-shaped smoke; it is never enabled by ordinary CI. */
class ConfiguredAiBusinessSmokeTest {
    @Test
    void realLeaveRequirementReturnsPlatformShapedDraft() throws Exception {
        String key = System.getenv("AI_API_KEY");
        Assumptions.assumeTrue("true".equalsIgnoreCase(System.getenv("AI_REAL_SMOKE_TEST"))
                && "true".equalsIgnoreCase(System.getenv("AI_ENABLED")) && key != null && !key.isBlank());
        ObjectMapper mapper = new ObjectMapper();
        ConfiguredAiModelGateway gateway = new ConfiguredAiModelGateway(mapper, true,
                System.getenv().getOrDefault("AI_BASE_URL", "https://api.deepseek.com"), key,
                System.getenv().getOrDefault("AI_MODEL", "deepseek-chat"), Duration.ofSeconds(10),
                Duration.ofSeconds(30), 1, 200, 512, false);
        String prompt = "Return strict JSON with keys requirementSummary, extractedFacts, assumptions, clarificationQuestions, unresolvedItems, formDraft, processDraft. "
                + "The form must include leaveDays as NUMBER and reason as TEXTAREA. The process must use only START, CONDITION, END and condition leaveDays gt 3. "
                + "Do not invent code or scripts.";
        JsonNode output = gateway.generate(prompt,
                "学生请假，填写原因和请假天数；超过3天需要额外负责人审批。", Duration.ofSeconds(30)).output();
        for (String keyName : new String[]{"requirementSummary", "extractedFacts", "assumptions", "clarificationQuestions", "unresolvedItems", "formDraft", "processDraft"}) {
            assertThat(output.has(keyName)).as("required output key %s", keyName).isTrue();
        }
        assertThat(output.path("formDraft").path("fields").isArray()).isTrue();
        assertThat(output.path("processDraft").path("nodes").isArray()).isTrue();
        FormSchema schema = mapper.treeToValue(output.path("formDraft"), FormSchema.class);
        assertThat(schema.fields()).anyMatch(field -> field.stableKey().equals("leaveDays") && field.type() == FieldType.NUMBER);
        assertThat(schema.fields()).anyMatch(field -> field.stableKey().equals("reason") && field.type() == FieldType.TEXTAREA);
        ProcessDsl dsl = mapper.treeToValue(output.path("processDraft"), ProcessDsl.class);
        assertThat(dsl.nodes()).isNotEmpty();
    }
}
