package com.campusworkflow.workflowruntime.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("cc_notification")
public class CcNotification {
    @TableId private Long id;
    private Long processInstanceId;
    private Integer roundNumber;
    private String nodeId;
    private Long recipientUserId;
    public void setProcessInstanceId(Long value) { this.processInstanceId = value; }
    public void setRoundNumber(Integer value) { this.roundNumber = value; }
    public void setNodeId(String value) { this.nodeId = value; }
    public void setRecipientUserId(Long value) { this.recipientUserId = value; }
}
