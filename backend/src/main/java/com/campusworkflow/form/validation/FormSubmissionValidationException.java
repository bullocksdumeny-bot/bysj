package com.campusworkflow.form.validation;

import java.util.List;

public class FormSubmissionValidationException extends RuntimeException {
    private final List<FieldValidationError> errors;

    public FormSubmissionValidationException(List<FieldValidationError> errors) {
        super("Form submission validation failed");
        this.errors = List.copyOf(errors);
    }

    public List<FieldValidationError> getErrors() {
        return errors;
    }
}

