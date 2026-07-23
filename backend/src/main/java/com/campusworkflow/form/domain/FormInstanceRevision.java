package com.campusworkflow.form.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("form_instance_revision")
public class FormInstanceRevision {
    @TableId private Long id;
    private Long formInstanceId;
    private Long formVersionId;
    private Integer revisionNumber;
    private String submissionType;
    private Long sourceTaskId;
    private String dataJson;
    private Long createdBy;
    private LocalDateTime createdAt;
    private String checksum;

    public Long getId() { return id; }
    public void setId(Long value) { this.id = value; }
    public Long getFormInstanceId() { return formInstanceId; }
    public void setFormInstanceId(Long value) { this.formInstanceId = value; }
    public Long getFormVersionId() { return formVersionId; }
    public void setFormVersionId(Long value) { this.formVersionId = value; }
    public Integer getRevisionNumber() { return revisionNumber; }
    public void setRevisionNumber(Integer value) { this.revisionNumber = value; }
    public String getSubmissionType() { return submissionType; }
    public void setSubmissionType(String value) { this.submissionType = value; }
    public Long getSourceTaskId() { return sourceTaskId; }
    public void setSourceTaskId(Long value) { this.sourceTaskId = value; }
    public String getDataJson() { return dataJson; }
    public void setDataJson(String value) { this.dataJson = value; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long value) { this.createdBy = value; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime value) { this.createdAt = value; }
    public String getChecksum() { return checksum; }
    public void setChecksum(String value) { this.checksum = value; }
}
