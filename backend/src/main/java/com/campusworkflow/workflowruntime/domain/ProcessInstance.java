package com.campusworkflow.workflowruntime.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDateTime;

@TableName("process_instance")
public class ProcessInstance {
    @TableId private Long id;
    private Long processDefinitionId;
    private Long processVersionId;
    private Long formInstanceId;
    private Long formVersionId;
    private Long currentFormRevisionId;
    private Long applicantUserId;
    private Integer currentRound;
    private String status;
    private String currentNodeId;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime updatedAt;
    @Version private Integer version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProcessDefinitionId() { return processDefinitionId; }
    public void setProcessDefinitionId(Long value) { this.processDefinitionId = value; }
    public Long getProcessVersionId() { return processVersionId; }
    public void setProcessVersionId(Long value) { this.processVersionId = value; }
    public Long getFormInstanceId() { return formInstanceId; }
    public void setFormInstanceId(Long value) { this.formInstanceId = value; }
    public Long getFormVersionId() { return formVersionId; }
    public void setFormVersionId(Long value) { this.formVersionId = value; }
    public Long getCurrentFormRevisionId() { return currentFormRevisionId; }
    public void setCurrentFormRevisionId(Long value) { this.currentFormRevisionId = value; }
    public Long getApplicantUserId() { return applicantUserId; }
    public void setApplicantUserId(Long value) { this.applicantUserId = value; }
    public Integer getCurrentRound() { return currentRound; }
    public void setCurrentRound(Integer value) { this.currentRound = value; }
    public String getStatus() { return status; }
    public void setStatus(String value) { this.status = value; }
    public String getCurrentNodeId() { return currentNodeId; }
    public void setCurrentNodeId(String value) { this.currentNodeId = value; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime value) { this.startedAt = value; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime value) { this.completedAt = value; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime value) { this.updatedAt = value; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer value) { this.version = value; }
}
