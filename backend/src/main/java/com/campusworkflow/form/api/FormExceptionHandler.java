package com.campusworkflow.form.api;

import com.campusworkflow.common.api.ApiResponse;
import com.campusworkflow.common.api.ErrorCode;
import com.campusworkflow.form.validation.FieldValidationError;
import com.campusworkflow.form.validation.FormSubmissionValidationException;
import org.springframework.http.ResponseEntity;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FormExceptionHandler {
    @ExceptionHandler(FormSubmissionValidationException.class)
    public ResponseEntity<ApiResponse<List<FieldValidationError>>> handle(
            FormSubmissionValidationException exception) {
        return ResponseEntity.badRequest().body(new ApiResponse<>(
                "FORM-0400",
                "Form submission validation failed",
                exception.getErrors(),
                Instant.now()
        ));
    }
}
