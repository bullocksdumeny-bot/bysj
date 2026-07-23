package com.campusworkflow.workflowruntime.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("transition_history")
public class TransitionHistory {
    @TableId private Long id;
    private Long processInstanceId;
    private Integer roundNumber;
    private Long taskInstanceId;
    private String eventType;
    private String fromNodeId;
    private String toNodeId;
    private Long actorUserId;
    private String detailJson;
    private LocalDateTime occurredAt;

    public Long getId() { return id; }
    public void setId(Long value) { this.id = value; }
    public Long getProcessInstanceId() { return processInstanceId; }
    public void setProcessInstanceId(Long value) { this.processInstanceId = value; }
    public Integer getRoundNumber() { return roundNumber; }
    public void setRoundNumber(Integer value) { this.roundNumber = value; }
    public Long getTaskInstanceId() { return taskInstanceId; }
    public void setTaskInstanceId(Long value) { this.taskInstanceId = value; }
    public String getEventType() { return eventType; }
    public void setEventType(String value) { this.eventType = value; }
    public String getFromNodeId() { return fromNodeId; }
    public void setFromNodeId(String value) { this.fromNodeId = value; }
    public String getToNodeId() { return toNodeId; }
    public void setToNodeId(String value) { this.toNodeId = value; }
    public Long getActorUserId() { return actorUserId; }
    public void setActorUserId(Long value) { this.actorUserId = value; }
    public String getDetailJson() { return detailJson; }
    public void setDetailJson(String value) { this.detailJson = value; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime value) { this.occurredAt = value; }
}
