package com.campusworkflow.form.validation;

import com.campusworkflow.common.api.ErrorCode;
import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.form.schema.FieldType;
import com.campusworkflow.form.schema.FormFieldDefinition;
import com.campusworkflow.form.schema.FormSchema;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

@Component
public class FormSchemaValidator {
    public void validate(FormSchema schema) {
        Set<String> keys = new HashSet<>();
        for (FormFieldDefinition field : schema.fields()) {
            if (!keys.add(field.stableKey())) {
                invalid("Duplicate stableKey: " + field.stableKey());
            }
            if ((field.type() == FieldType.SELECT || field.type() == FieldType.RADIO
                    || field.type() == FieldType.CHECKBOX) && field.safeOptions().isEmpty()) {
                invalid(field.stableKey() + " requires at least one option");
            }
            if (field.safeOptions().stream().map(option -> option.value()).distinct().count()
                    != field.safeOptions().size()) {
                invalid(field.stableKey() + " contains duplicate option values");
            }
            if (field.min() != null && field.max() != null && field.min().compareTo(field.max()) > 0) {
                invalid(field.stableKey() + " min cannot exceed max");
            }
            if (field.minLength() != null && field.maxLength() != null
                    && field.minLength() > field.maxLength()) {
                invalid(field.stableKey() + " minLength cannot exceed maxLength");
            }
            if (field.regex() != null && !field.regex().isBlank()) {
                try {
                    Pattern.compile(field.regex());
                } catch (PatternSyntaxException exception) {
                    invalid(field.stableKey() + " has invalid regex");
                }
            }
            validateDefault(field);
        }
        for (FormFieldDefinition field : schema.fields()) {
            if (field.visibleWhen() != null) {
                if (!keys.contains(field.visibleWhen().fieldKey())) {
                    invalid(field.stableKey() + " visibleWhen references an unknown field");
                }
                if (field.stableKey().equals(field.visibleWhen().fieldKey())) {
                    invalid(field.stableKey() + " cannot depend on itself");
                }
            }
        }
    }

    private void validateDefault(FormFieldDefinition field) {
        JsonNode value = field.defaultValue();
        if (value == null || value.isNull()) {
            return;
        }
        boolean valid = switch (field.type()) {
            case TEXT, TEXTAREA -> value.isTextual();
            case NUMBER -> value.isNumber();
            case SELECT, RADIO -> value.isTextual()
                    && field.safeOptions().stream().anyMatch(option -> option.value().equals(value.textValue()));
            case CHECKBOX -> value.isArray()
                    && java.util.stream.StreamSupport.stream(value.spliterator(), false)
                    .allMatch(item -> item.isTextual() && field.safeOptions().stream()
                            .anyMatch(option -> option.value().equals(item.textValue())));
            case DATE -> value.isTextual() && validDate(value.textValue());
            case DATETIME -> value.isTextual() && validDateTime(value.textValue());
            case USER_SELECTOR, DEPARTMENT_SELECTOR -> value.isIntegralNumber();
            case FILE -> false;
        };
        if (!valid) {
            invalid(field.stableKey() + " defaultValue does not match its field type");
        }
    }

    private boolean validDate(String value) {
        try {
            LocalDate.parse(value);
            return true;
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    private boolean validDateTime(String value) {
        try {
            OffsetDateTime.parse(value);
            return true;
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    private void invalid(String message) {
        throw new BusinessException(ErrorCode.INVALID_REQUEST, message);
    }
}
