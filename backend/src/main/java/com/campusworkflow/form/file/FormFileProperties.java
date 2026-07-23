package com.campusworkflow.form.file;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.util.List;

@ConfigurationProperties(prefix = "form.file")
public record FormFileProperties(
        Path storagePath,
        long maxSize,
        List<String> allowedExtensions,
        List<String> allowedContentTypes
) {
}

