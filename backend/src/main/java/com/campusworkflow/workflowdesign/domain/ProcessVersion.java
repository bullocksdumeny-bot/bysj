package com.campusworkflow.workflowdesign.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("process_version")
public class ProcessVersion {
    @TableId private Long id;
    private Long processDefinitionId;
    private Integer versionNo;
    private String lifecycleStatus;
    private Long formVersionId;
    private String dslJson;
    private Long publishedBy;
    private LocalDateTime publishedAt;
    private Boolean warningsConfirmed;
    private Long createdBy;
    private Long testedBy;
    private LocalDateTime testedAt;
    private String testComment;
    private Long reviewedBy;
    private LocalDateTime reviewedAt;
    private String reviewComment;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProcessDefinitionId() { return processDefinitionId; }
    public void setProcessDefinitionId(Long processDefinitionId) { this.processDefinitionId = processDefinitionId; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getLifecycleStatus() { return lifecycleStatus; }
    public void setLifecycleStatus(String value) { this.lifecycleStatus = value; }
    public Long getFormVersionId() { return formVersionId; }
    public void setFormVersionId(Long formVersionId) { this.formVersionId = formVersionId; }
    public String getDslJson() { return dslJson; }
    public void setDslJson(String dslJson) { this.dslJson = dslJson; }
    public Long getPublishedBy() { return publishedBy; }
    public void setPublishedBy(Long publishedBy) { this.publishedBy = publishedBy; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public Boolean getWarningsConfirmed() { return warningsConfirmed; }
    public void setWarningsConfirmed(Boolean warningsConfirmed) { this.warningsConfirmed = warningsConfirmed; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long value) { this.createdBy = value; }
    public Long getTestedBy() { return testedBy; }
    public void setTestedBy(Long value) { this.testedBy = value; }
    public LocalDateTime getTestedAt() { return testedAt; }
    public void setTestedAt(LocalDateTime value) { this.testedAt = value; }
    public String getTestComment() { return testComment; }
    public void setTestComment(String value) { this.testComment = value; }
    public Long getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Long value) { this.reviewedBy = value; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime value) { this.reviewedAt = value; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String value) { this.reviewComment = value; }
}
