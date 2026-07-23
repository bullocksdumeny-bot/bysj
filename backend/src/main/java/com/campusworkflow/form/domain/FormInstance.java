package com.campusworkflow.form.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("form_instance")
public class FormInstance {
    @TableId
    private Long id;
    private Long formDefinitionId;
    private Long formVersionId;
    private Long currentRevisionId;
    private Long applicantUserId;
    private LocalDateTime submittedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFormDefinitionId() { return formDefinitionId; }
    public void setFormDefinitionId(Long formDefinitionId) { this.formDefinitionId = formDefinitionId; }
    public Long getFormVersionId() { return formVersionId; }
    public void setFormVersionId(Long formVersionId) { this.formVersionId = formVersionId; }
    public Long getCurrentRevisionId() { return currentRevisionId; }
    public void setCurrentRevisionId(Long value) { this.currentRevisionId = value; }
    public Long getApplicantUserId() { return applicantUserId; }
    public void setApplicantUserId(Long applicantUserId) { this.applicantUserId = applicantUserId; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
}
