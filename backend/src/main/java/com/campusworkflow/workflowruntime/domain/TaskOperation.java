package com.campusworkflow.workflowruntime.domain;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
@TableName("task_operation")
public class TaskOperation {
    @TableId private Long id; private Long taskInstanceId; private String operationType;
    private Long originalAssigneeUserId; private Long actualAssigneeUserId; private Long operatorUserId;
    private Long targetUserId; private String reason; private LocalDateTime operatedAt;
    public Long getId(){return id;} public void setId(Long v){id=v;} public Long getTaskInstanceId(){return taskInstanceId;} public void setTaskInstanceId(Long v){taskInstanceId=v;}
    public String getOperationType(){return operationType;} public void setOperationType(String v){operationType=v;} public Long getOriginalAssigneeUserId(){return originalAssigneeUserId;} public void setOriginalAssigneeUserId(Long v){originalAssigneeUserId=v;}
    public Long getActualAssigneeUserId(){return actualAssigneeUserId;} public void setActualAssigneeUserId(Long v){actualAssigneeUserId=v;} public Long getOperatorUserId(){return operatorUserId;} public void setOperatorUserId(Long v){operatorUserId=v;}
    public Long getTargetUserId(){return targetUserId;} public void setTargetUserId(Long v){targetUserId=v;} public String getReason(){return reason;} public void setReason(String v){reason=v;} public LocalDateTime getOperatedAt(){return operatedAt;} public void setOperatedAt(LocalDateTime v){operatedAt=v;}
}
