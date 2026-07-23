package com.campusworkflow.form.api;

import com.campusworkflow.form.validation.FieldValidationError;
import com.campusworkflow.form.validation.FormSubmissionValidationException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FormExceptionHandlerTest {
    @Test
    void returnsFieldErrorsWithBadRequestStatus() {
        var response = new FormExceptionHandler().handle(new FormSubmissionValidationException(
                List.of(new FieldValidationError("amount", "MAX", "Maximum value is 10"))));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().data()).hasSize(1);
    }
}
