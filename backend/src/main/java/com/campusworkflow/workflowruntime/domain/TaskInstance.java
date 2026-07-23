package com.campusworkflow.workflowruntime.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDateTime;

@TableName("task_instance")
public class TaskInstance {
    @TableId private Long id;
    private Long processInstanceId;
    private Integer roundNumber;
    private String nodeId;
    private String nodeName;
    private String nodeType;
    private Long assigneeUserId;
    private String status;
    private String resultComment;
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
    @Version private Integer version;

    public Long getId() { return id; }
    public void setId(Long value) { this.id = value; }
    public Long getProcessInstanceId() { return processInstanceId; }
    public void setProcessInstanceId(Long value) { this.processInstanceId = value; }
    public Integer getRoundNumber() { return roundNumber; }
    public void setRoundNumber(Integer value) { this.roundNumber = value; }
    public String getNodeId() { return nodeId; }
    public void setNodeId(String value) { this.nodeId = value; }
    public String getNodeName() { return nodeName; }
    public void setNodeName(String value) { this.nodeName = value; }
    public String getNodeType() { return nodeType; }
    public void setNodeType(String value) { this.nodeType = value; }
    public Long getAssigneeUserId() { return assigneeUserId; }
    public void setAssigneeUserId(Long value) { this.assigneeUserId = value; }
    public String getStatus() { return status; }
    public void setStatus(String value) { this.status = value; }
    public String getResultComment() { return resultComment; }
    public void setResultComment(String value) { this.resultComment = value; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime value) { this.createdAt = value; }
    public LocalDateTime getHandledAt() { return handledAt; }
    public void setHandledAt(LocalDateTime value) { this.handledAt = value; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer value) { this.version = value; }
}
