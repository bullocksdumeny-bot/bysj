package com.campusworkflow.workflowdesign.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDateTime;

@TableName("workflow_definition")
public class WorkflowDefinition {
    @TableId
    private Long id;
    private String code;
    private String name;
    private String description;
    private Long formVersionId;
    private Long activeVersionId;
    private String status;
    private String lifecycleStatus;
    private String dslJson;
    private Long createdBy;
    private LocalDateTime createdAt;
    private Long updatedBy;
    private LocalDateTime updatedAt;
    private Long publishedBy;
    private LocalDateTime publishedAt;
    private Boolean warningsConfirmed;
    private Long testedBy;
    private LocalDateTime testedAt;
    private String testComment;
    private String reviewComment;
    @Version
    private Integer version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Long getFormVersionId() { return formVersionId; }
    public void setFormVersionId(Long formVersionId) { this.formVersionId = formVersionId; }
    public Long getActiveVersionId() { return activeVersionId; }
    public void setActiveVersionId(Long activeVersionId) { this.activeVersionId = activeVersionId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getLifecycleStatus() { return lifecycleStatus; }
    public void setLifecycleStatus(String value) { this.lifecycleStatus = value; }
    public String getDslJson() { return dslJson; }
    public void setDslJson(String dslJson) { this.dslJson = dslJson; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Long getPublishedBy() { return publishedBy; }
    public void setPublishedBy(Long publishedBy) { this.publishedBy = publishedBy; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public Boolean getWarningsConfirmed() { return warningsConfirmed; }
    public void setWarningsConfirmed(Boolean warningsConfirmed) { this.warningsConfirmed = warningsConfirmed; }
    public Long getTestedBy() { return testedBy; }
    public void setTestedBy(Long value) { this.testedBy = value; }
    public LocalDateTime getTestedAt() { return testedAt; }
    public void setTestedAt(LocalDateTime value) { this.testedAt = value; }
    public String getTestComment() { return testComment; }
    public void setTestComment(String value) { this.testComment = value; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String value) { this.reviewComment = value; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
