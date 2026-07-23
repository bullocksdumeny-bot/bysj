package com.campusworkflow.workflowruntime.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("user_delegation")
public class UserDelegation {
    @TableId private Long id;
    private Long delegatorUserId;
    private Long delegateUserId;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private String reason;
    private Boolean enabled;
    private LocalDateTime createdAt;
    public Long getId(){return id;} public void setId(Long v){id=v;}
    public Long getDelegatorUserId(){return delegatorUserId;} public void setDelegatorUserId(Long v){delegatorUserId=v;}
    public Long getDelegateUserId(){return delegateUserId;} public void setDelegateUserId(Long v){delegateUserId=v;}
    public LocalDateTime getStartsAt(){return startsAt;} public void setStartsAt(LocalDateTime v){startsAt=v;}
    public LocalDateTime getEndsAt(){return endsAt;} public void setEndsAt(LocalDateTime v){endsAt=v;}
    public String getReason(){return reason;} public void setReason(String v){reason=v;}
    public Boolean getEnabled(){return enabled;} public void setEnabled(Boolean v){enabled=v;}
    public LocalDateTime getCreatedAt(){return createdAt;} public void setCreatedAt(LocalDateTime v){createdAt=v;}
}
