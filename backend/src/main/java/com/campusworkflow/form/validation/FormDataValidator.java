package com.campusworkflow.form.validation;

import com.campusworkflow.form.domain.FormFile;
import com.campusworkflow.form.infrastructure.FormFileMapper;
import com.campusworkflow.form.schema.FieldOption;
import com.campusworkflow.form.schema.FieldType;
import com.campusworkflow.form.schema.FormFieldDefinition;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.form.schema.VisibleWhen;
import com.campusworkflow.identity.domain.Department;
import com.campusworkflow.identity.domain.User;
import com.campusworkflow.identity.infrastructure.DepartmentMapper;
import com.campusworkflow.identity.infrastructure.UserMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class FormDataValidator {
    private final UserMapper userMapper;
    private final DepartmentMapper departmentMapper;
    private final FormFileMapper fileMapper;

    public FormDataValidator(UserMapper userMapper, DepartmentMapper departmentMapper, FormFileMapper fileMapper) {
        this.userMapper = userMapper;
        this.departmentMapper = departmentMapper;
        this.fileMapper = fileMapper;
    }

    public FormValidationResult validate(FormSchema schema, Map<String, JsonNode> input, Long submitterUserId) {
        List<FieldValidationError> errors = new ArrayList<>();
        Map<String, JsonNode> normalized = new LinkedHashMap<>();
        Set<String> knownKeys = schema.fields().stream().map(FormFieldDefinition::stableKey)
                .collect(java.util.stream.Collectors.toSet());
        input.keySet().stream().filter(key -> !knownKeys.contains(key))
                .forEach(key -> errors.add(error(key, "UNKNOWN_FIELD", "Unknown field")));

        for (FormFieldDefinition field : schema.fields()) {
            if (!isVisible(field.visibleWhen(), input)) {
                continue;
            }
            JsonNode value = input.get(field.stableKey());
            if (empty(value) && field.defaultValue() != null && !field.defaultValue().isNull()) {
                value = field.defaultValue();
            }
            if (empty(value)) {
                if (field.required()) {
                    errors.add(error(field.stableKey(), "REQUIRED", field.label() + " is required"));
                }
                continue;
            }
            int before = errors.size();
            validateValue(field, value, submitterUserId, errors);
            if (errors.size() == before) {
                normalized.put(field.stableKey(), value.deepCopy());
            }
        }
        return new FormValidationResult(List.copyOf(errors), Map.copyOf(normalized));
    }

    private void validateValue(FormFieldDefinition field, JsonNode value, Long submitterUserId,
                               List<FieldValidationError> errors) {
        switch (field.type()) {
            case TEXT, TEXTAREA -> validateText(field, value, errors);
            case NUMBER -> validateNumber(field, value, errors);
            case SELECT, RADIO -> validateSingleOption(field, value, errors);
            case CHECKBOX -> validateCheckbox(field, value, errors);
            case DATE -> validateDate(field, value, errors);
            case DATETIME -> validateDateTime(field, value, errors);
            case FILE -> validateFile(field, value, submitterUserId, errors);
            case USER_SELECTOR -> validateUser(field, value, errors);
            case DEPARTMENT_SELECTOR -> validateDepartment(field, value, errors);
        }
    }

    private void validateText(FormFieldDefinition field, JsonNode value, List<FieldValidationError> errors) {
        if (!value.isTextual()) {
            typeError(field, errors);
            return;
        }
        String text = value.textValue();
        if (field.minLength() != null && text.length() < field.minLength()) {
            errors.add(error(field.stableKey(), "MIN_LENGTH", "Minimum length is " + field.minLength()));
        }
        if (field.maxLength() != null && text.length() > field.maxLength()) {
            errors.add(error(field.stableKey(), "MAX_LENGTH", "Maximum length is " + field.maxLength()));
        }
        if (field.regex() != null && !field.regex().isBlank() && !Pattern.matches(field.regex(), text)) {
            errors.add(error(field.stableKey(), "REGEX", "Value does not match the required format"));
        }
    }

    private void validateNumber(FormFieldDefinition field, JsonNode value, List<FieldValidationError> errors) {
        if (!value.isNumber()) {
            typeError(field, errors);
            return;
        }
        BigDecimal number = value.decimalValue();
        if (field.min() != null && number.compareTo(field.min()) < 0) {
            errors.add(error(field.stableKey(), "MIN", "Minimum value is " + field.min()));
        }
        if (field.max() != null && number.compareTo(field.max()) > 0) {
            errors.add(error(field.stableKey(), "MAX", "Maximum value is " + field.max()));
        }
    }

    private void validateSingleOption(FormFieldDefinition field, JsonNode value,
                                      List<FieldValidationError> errors) {
        if (!value.isTextual()) {
            typeError(field, errors);
            return;
        }
        if (!optionValues(field).contains(value.textValue())) {
            errors.add(error(field.stableKey(), "OPTION", "Value is not an allowed option"));
        }
    }

    private void validateCheckbox(FormFieldDefinition field, JsonNode value,
                                  List<FieldValidationError> errors) {
        if (!value.isArray()) {
            typeError(field, errors);
            return;
        }
        Set<String> allowed = optionValues(field);
        for (JsonNode item : value) {
            if (!item.isTextual() || !allowed.contains(item.textValue())) {
                errors.add(error(field.stableKey(), "OPTION", "Contains an invalid option"));
                return;
            }
        }
        int size = value.size();
        if (field.minLength() != null && size < field.minLength()) {
            errors.add(error(field.stableKey(), "MIN_LENGTH", "Select at least " + field.minLength()));
        }
        if (field.maxLength() != null && size > field.maxLength()) {
            errors.add(error(field.stableKey(), "MAX_LENGTH", "Select at most " + field.maxLength()));
        }
    }

    private void validateDate(FormFieldDefinition field, JsonNode value, List<FieldValidationError> errors) {
        if (!value.isTextual()) {
            typeError(field, errors);
            return;
        }
        try {
            LocalDate.parse(value.textValue());
        } catch (DateTimeParseException exception) {
            errors.add(error(field.stableKey(), "DATE", "Use ISO date format YYYY-MM-DD"));
        }
    }

    private void validateDateTime(FormFieldDefinition field, JsonNode value, List<FieldValidationError> errors) {
        if (!value.isTextual()) {
            typeError(field, errors);
            return;
        }
        try {
            OffsetDateTime.parse(value.textValue());
        } catch (DateTimeParseException exception) {
            errors.add(error(field.stableKey(), "DATETIME", "Use ISO datetime with timezone"));
        }
    }

    private void validateFile(FormFieldDefinition field, JsonNode value, Long submitterUserId,
                              List<FieldValidationError> errors) {
        if (!value.isTextual()) {
            typeError(field, errors);
            return;
        }
        FormFile file = fileMapper.selectById(value.textValue());
        if (file == null || !file.getUploaderUserId().equals(submitterUserId)) {
            errors.add(error(field.stableKey(), "FILE", "File does not exist or is not owned by submitter"));
            return;
        }
        if (field.maxFileSize() != null && file.getSizeBytes() > field.maxFileSize()) {
            errors.add(error(field.stableKey(), "FILE_SIZE", "File exceeds field size limit"));
        }
        if (!field.safeAllowedFileTypes().isEmpty()) {
            String extension = extension(file.getOriginalName());
            boolean allowed = field.safeAllowedFileTypes().stream().map(String::toLowerCase)
                    .anyMatch(type -> type.equals(file.getContentType().toLowerCase()) || type.equals(extension));
            if (!allowed) {
                errors.add(error(field.stableKey(), "FILE_TYPE", "File type is not allowed"));
            }
        }
    }

    private void validateUser(FormFieldDefinition field, JsonNode value, List<FieldValidationError> errors) {
        if (!value.canConvertToLong() || !value.isIntegralNumber()) {
            typeError(field, errors);
            return;
        }
        User user = userMapper.selectById(value.longValue());
        if (user == null || !Boolean.TRUE.equals(user.getEnabled())) {
            errors.add(error(field.stableKey(), "USER", "Selected user is unavailable"));
        }
    }

    private void validateDepartment(FormFieldDefinition field, JsonNode value,
                                    List<FieldValidationError> errors) {
        if (!value.canConvertToLong() || !value.isIntegralNumber()) {
            typeError(field, errors);
            return;
        }
        Department department = departmentMapper.selectById(value.longValue());
        if (department == null || !Boolean.TRUE.equals(department.getEnabled())) {
            errors.add(error(field.stableKey(), "DEPARTMENT", "Selected department is unavailable"));
        }
    }

    private boolean isVisible(VisibleWhen condition, Map<String, JsonNode> values) {
        if (condition == null) {
            return true;
        }
        JsonNode actual = values.get(condition.fieldKey());
        return switch (condition.operator()) {
            case EQUALS -> java.util.Objects.equals(actual, condition.value());
            case NOT_EQUALS -> !java.util.Objects.equals(actual, condition.value());
            case IN -> condition.value() != null && condition.value().isArray()
                    && java.util.stream.StreamSupport.stream(condition.value().spliterator(), false)
                    .anyMatch(candidate -> java.util.Objects.equals(candidate, actual));
            case NOT_EMPTY -> !empty(actual);
        };
    }

    private boolean empty(JsonNode node) {
        return node == null || node.isNull()
                || (node.isTextual() && node.textValue().isBlank())
                || (node.isArray() && node.isEmpty());
    }

    private Set<String> optionValues(FormFieldDefinition field) {
        return field.safeOptions().stream().map(FieldOption::value).collect(java.util.stream.Collectors.toSet());
    }

    private String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot).toLowerCase();
    }

    private void typeError(FormFieldDefinition field, List<FieldValidationError> errors) {
        errors.add(error(field.stableKey(), "TYPE", "Value has the wrong type for " + field.type()));
    }

    private FieldValidationError error(String key, String code, String message) {
        return new FieldValidationError(key, code, message);
    }
}

