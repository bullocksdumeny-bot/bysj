package com.campusworkflow.workflowruntime.domain;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
@TableName("user_notification") public class UserNotification {
 @TableId private Long id; private Long recipientUserId; private String eventKey; private String notificationType; private String title; private String body; private String referenceType; private Long referenceId; private LocalDateTime createdAt; private LocalDateTime readAt;
 public Long getId(){return id;} public void setId(Long v){id=v;} public Long getRecipientUserId(){return recipientUserId;} public void setRecipientUserId(Long v){recipientUserId=v;} public String getEventKey(){return eventKey;} public void setEventKey(String v){eventKey=v;} public String getNotificationType(){return notificationType;} public void setNotificationType(String v){notificationType=v;} public String getTitle(){return title;} public void setTitle(String v){title=v;} public String getBody(){return body;} public void setBody(String v){body=v;} public String getReferenceType(){return referenceType;} public void setReferenceType(String v){referenceType=v;} public Long getReferenceId(){return referenceId;} public void setReferenceId(Long v){referenceId=v;} public LocalDateTime getCreatedAt(){return createdAt;} public void setCreatedAt(LocalDateTime v){createdAt=v;} public LocalDateTime getReadAt(){return readAt;} public void setReadAt(LocalDateTime v){readAt=v;}
}
