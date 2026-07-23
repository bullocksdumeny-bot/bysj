package com.campusworkflow.form.validation;

import com.campusworkflow.form.infrastructure.FormFileMapper;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.identity.infrastructure.DepartmentMapper;
import com.campusworkflow.identity.infrastructure.UserMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class FormValidationContractTest {
    @Test
    void backendMatchesSharedValidationCases() throws IOException {
        var objectMapper = JsonMapper.builder().findAndAddModules().build();
        Contract contract = objectMapper.readValue(
                getClass().getResourceAsStream("/contracts/form-validation-cases.json"),
                Contract.class);
        FormDataValidator validator = new FormDataValidator(
                mock(UserMapper.class), mock(DepartmentMapper.class), mock(FormFileMapper.class));

        for (Case testCase : contract.cases()) {
            List<String> actual = validator.validate(contract.schema(), testCase.data(), 1L).errors()
                    .stream().map(error -> error.stableKey() + ":" + error.code()).toList();
            assertThat(actual).as(testCase.name()).containsExactlyElementsOf(testCase.expected());
        }
    }

    record Contract(FormSchema schema, List<Case> cases) {
    }

    record Case(String name, Map<String, JsonNode> data, List<String> expected) {
    }
}

