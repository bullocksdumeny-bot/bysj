package com.campusworkflow.form.application;

import com.campusworkflow.form.domain.FormInstanceRevision;
import com.campusworkflow.form.domain.FormSubmissionType;
import com.campusworkflow.form.infrastructure.FormInstanceRevisionMapper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

@Service
public class FormRevisionService {
    private final FormInstanceRevisionMapper mapper;

    public FormRevisionService(FormInstanceRevisionMapper mapper) {
        this.mapper = mapper;
    }

    public FormInstanceRevision create(Long formInstanceId, Long formVersionId, int revisionNumber,
                                       FormSubmissionType submissionType, Long sourceTaskId,
                                       String canonicalDataJson, Long createdBy) {
        FormInstanceRevision revision = new FormInstanceRevision();
        revision.setFormInstanceId(formInstanceId);
        revision.setFormVersionId(formVersionId);
        revision.setRevisionNumber(revisionNumber);
        revision.setSubmissionType(submissionType.name());
        revision.setSourceTaskId(sourceTaskId);
        revision.setDataJson(canonicalDataJson);
        revision.setCreatedBy(createdBy);
        revision.setCreatedAt(LocalDateTime.now());
        revision.setChecksum(sha256(canonicalDataJson));
        mapper.insert(revision);
        return revision;
    }

    public FormInstanceRevision required(Long id) {
        FormInstanceRevision revision = mapper.selectById(id);
        if (revision == null) throw new IllegalStateException("Current form revision does not exist");
        return revision;
    }

    public List<FormInstanceRevision> revisions(Long formInstanceId) {
        return mapper.findByInstanceId(formInstanceId);
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
