package com.campusworkflow.form.file;

import com.campusworkflow.common.api.ErrorCode;
import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.form.domain.FormFile;
import com.campusworkflow.form.infrastructure.FormFileMapper;
import com.campusworkflow.identity.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;
import java.util.Map;
import java.util.List;

@Service
public class FormFileService {
    private final FormFileMapper mapper;
    private final FormFileProperties properties;

    public FormFileService(FormFileMapper mapper, FormFileProperties properties) {
        this.mapper = mapper;
        this.properties = properties;
    }

    @Transactional
    public FormFile upload(MultipartFile multipartFile, AuthenticatedUser uploader) {
        validate(multipartFile);
        String id = UUID.randomUUID().toString();
        String extension = extension(multipartFile.getOriginalFilename());
        String storageName = id + (extension.isEmpty() ? "" : "." + extension);
        Path root = properties.storagePath().toAbsolutePath().normalize();
        Path destination = root.resolve(storageName).normalize();
        if (!destination.startsWith(root)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Invalid file name");
        }
        try {
            Files.createDirectories(root);
            Files.copy(multipartFile.getInputStream(), destination, StandardCopyOption.REPLACE_EXISTING);
            FormFile file = new FormFile();
            file.setId(id);
            file.setUploaderUserId(uploader.id());
            file.setOriginalName(multipartFile.getOriginalFilename());
            file.setStorageName(storageName);
            file.setContentType(multipartFile.getContentType().toLowerCase(Locale.ROOT));
            file.setSizeBytes(multipartFile.getSize());
            file.setCreatedAt(LocalDateTime.now());
            mapper.insert(file);
            return file;
        } catch (IOException exception) {
            throw new IllegalStateException("Could not store uploaded file", exception);
        } catch (RuntimeException exception) {
            try {
                Files.deleteIfExists(destination);
            } catch (IOException ignored) {
                // Database error remains the primary failure.
            }
            throw exception;
        }
    }

    private void validate(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (file.isEmpty() || name == null || name.isBlank() || name.length() > 255
                || name.contains("..") || name.contains("/") || name.contains("\\")
                || name.chars().anyMatch(Character::isISOControl)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Invalid file name or empty file");
        }
        if (file.getSize() > properties.maxSize()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "File exceeds maximum size");
        }
        String extension = extension(name);
        if (properties.allowedExtensions().stream().map(value -> value.toLowerCase(Locale.ROOT))
                .noneMatch(extension::equals)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "File extension is not allowed");
        }
        String contentType = file.getContentType();
        if (contentType == null || properties.allowedContentTypes().stream()
                .map(value -> value.toLowerCase(Locale.ROOT))
                .noneMatch(value -> value.equals(contentType.toLowerCase(Locale.ROOT)))) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "File content type is not allowed");
        }
        Map<String, List<String>> compatibleTypes = Map.of(
                "pdf", List.of("application/pdf"),
                "png", List.of("image/png"),
                "jpg", List.of("image/jpeg"),
                "jpeg", List.of("image/jpeg"),
                "doc", List.of("application/msword"),
                "docx", List.of("application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
                "xls", List.of("application/vnd.ms-excel"),
                "xlsx", List.of("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
                "txt", List.of("text/plain")
        );
        if (!compatibleTypes.getOrDefault(extension, List.of())
                .contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "File extension and content type do not match");
        }
        try {
            if (!signatureMatches(extension, file.getBytes())) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "File content does not match its declared type");
            }
        } catch (IOException exception) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Could not inspect uploaded file");
        }
    }

    private boolean signatureMatches(String extension, byte[] bytes) {
        return switch (extension) {
            case "pdf" -> startsWith(bytes, 0x25, 0x50, 0x44, 0x46);
            case "png" -> startsWith(bytes, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
            case "jpg", "jpeg" -> startsWith(bytes, 0xFF, 0xD8, 0xFF);
            case "doc", "xls" -> startsWith(bytes, 0xD0, 0xCF, 0x11, 0xE0);
            case "docx", "xlsx" -> startsWith(bytes, 0x50, 0x4B, 0x03, 0x04);
            case "txt" -> java.util.stream.IntStream.range(0, Math.min(bytes.length, 4096))
                    .noneMatch(index -> bytes[index] == 0);
            default -> false;
        };
    }

    private boolean startsWith(byte[] bytes, int... signature) {
        if (bytes.length < signature.length) {
            return false;
        }
        for (int index = 0; index < signature.length; index++) {
            if ((bytes[index] & 0xFF) != signature[index]) {
                return false;
            }
        }
        return true;
    }

    private String extension(String name) {
        if (name == null) {
            return "";
        }
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
