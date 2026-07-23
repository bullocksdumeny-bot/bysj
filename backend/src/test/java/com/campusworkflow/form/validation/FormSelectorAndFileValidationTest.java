package com.campusworkflow.form.validation;

import com.campusworkflow.form.domain.FormFile;
import com.campusworkflow.form.infrastructure.FormFileMapper;
import com.campusworkflow.form.schema.FieldType;
import com.campusworkflow.form.schema.FormFieldDefinition;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.identity.domain.Department;
import com.campusworkflow.identity.domain.User;
import com.campusworkflow.identity.infrastructure.DepartmentMapper;
import com.campusworkflow.identity.infrastructure.UserMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FormSelectorAndFileValidationTest {
    @Test
    void validatesFileOwnershipTypeSizeAndSelectors() {
        UserMapper userMapper = mock(UserMapper.class);
        DepartmentMapper departmentMapper = mock(DepartmentMapper.class);
        FormFileMapper fileMapper = mock(FormFileMapper.class);
        User user = new User();
        user.setId(8L);
        user.setEnabled(true);
        Department department = new Department();
        department.setId(9L);
        department.setEnabled(true);
        FormFile file = new FormFile();
        file.setId("file-id");
        file.setUploaderUserId(3L);
        file.setOriginalName("proof.pdf");
        file.setContentType("application/pdf");
        file.setSizeBytes(1024L);
        when(userMapper.selectById(8L)).thenReturn(user);
        when(departmentMapper.selectById(9L)).thenReturn(department);
        when(fileMapper.selectById("file-id")).thenReturn(file);
        FormSchema schema = new FormSchema("Selectors", null, List.of(
                field("user", FieldType.USER_SELECTOR, List.of(), null, null),
                field("department", FieldType.DEPARTMENT_SELECTOR, List.of(), null, null),
                field("file", FieldType.FILE, List.of("application/pdf"), 2048L, null)
        ));
        var json = JsonMapper.builder().build();

        var result = new FormDataValidator(userMapper, departmentMapper, fileMapper).validate(schema, Map.of(
                "user", json.valueToTree(8),
                "department", json.valueToTree(9),
                "file", json.valueToTree("file-id")
        ), 3L);

        assertThat(result.errors()).isEmpty();
        assertThat(result.normalizedData()).containsOnlyKeys("user", "department", "file");
    }

    @Test
    void rejectsWrongFileOwner() {
        FormFileMapper fileMapper = mock(FormFileMapper.class);
        FormFile file = new FormFile();
        file.setId("file-id");
        file.setUploaderUserId(99L);
        file.setOriginalName("proof.pdf");
        file.setContentType("application/pdf");
        file.setSizeBytes(10L);
        when(fileMapper.selectById("file-id")).thenReturn(file);
        FormSchema schema = new FormSchema("File", null,
                List.of(field("file", FieldType.FILE, List.of("application/pdf"), 100L, null)));

        var result = new FormDataValidator(mock(UserMapper.class), mock(DepartmentMapper.class), fileMapper)
                .validate(schema, Map.of("file", JsonMapper.builder().build().valueToTree("file-id")), 3L);

        assertThat(result.errors()).extracting(FieldValidationError::code).containsExactly("FILE");
    }

    private FormFieldDefinition field(String key, FieldType type, List<String> fileTypes,
                                      Long maxFileSize, String regex) {
        return new FormFieldDefinition(key, key, type, true, null, null, List.of(),
                null, null, null, null, regex, null, false, false, true, fileTypes, maxFileSize);
    }
}

