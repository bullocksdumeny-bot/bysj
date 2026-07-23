package com.campusworkflow.workflowdesign.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("process_version")
public class ProcessVersion {
    @TableId private Long id;
    private Long processDefinitionId;
    private Integer versionNo;
    private Long formVersionId;
    private String dslJson;
    private Long publishedBy;
    private LocalDateTime publishedAt;
    private Boolean warningsConfirmed;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProcessDefinitionId() { return processDefinitionId; }
    public void setProcessDefinitionId(Long processDefinitionId) { this.processDefinitionId = processDefinitionId; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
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
}
