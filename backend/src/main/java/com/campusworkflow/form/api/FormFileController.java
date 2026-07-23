package com.campusworkflow.form.api;

import com.campusworkflow.common.api.ApiResponse;
import com.campusworkflow.form.domain.FormFile;
import com.campusworkflow.form.file.FormFileService;
import com.campusworkflow.identity.security.AuthenticatedUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/form-files")
public class FormFileController {
    private final FormFileService service;

    public FormFileController(FormFileService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('form:submit')")
    public ApiResponse<FormFile> upload(@RequestPart("file") MultipartFile file,
                                        @AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(service.upload(file, user));
    }
}

