package com.campusworkflow.form.file;

import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.form.infrastructure.FormFileMapper;
import com.campusworkflow.identity.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class FormFileServiceTest {
    @TempDir
    Path tempDir;

    @Test
    void storesValidatedFileUnderGeneratedName() {
        FormFileMapper mapper = mock(FormFileMapper.class);
        FormFileService service = new FormFileService(mapper, properties());
        var upload = new MockMultipartFile("file", "proof.pdf", "application/pdf", "%PDF-test".getBytes());
        var user = new AuthenticatedUser(3L, "student", "", "Student", true, List.of(), List.of());

        var stored = service.upload(upload, user);

        assertThat(stored.getOriginalName()).isEqualTo("proof.pdf");
        assertThat(stored.getStorageName()).doesNotContain("proof");
        assertThat(tempDir.resolve(stored.getStorageName())).exists();
        verify(mapper).insert(stored);
    }

    @Test
    void rejectsPathTraversalAndDisallowedType() {
        FormFileService service = new FormFileService(mock(FormFileMapper.class), properties());
        var user = new AuthenticatedUser(3L, "student", "", "Student", true, List.of(), List.of());

        assertThatThrownBy(() -> service.upload(
                new MockMultipartFile("file", "../evil.exe", "application/octet-stream", new byte[]{1}), user))
                .isInstanceOf(BusinessException.class);
    }

    private FormFileProperties properties() {
        return new FormFileProperties(tempDir, 1024, List.of("pdf"), List.of("application/pdf"));
    }
}
