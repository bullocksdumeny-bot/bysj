package com.campusworkflow.workflowruntime.application;
import com.campusworkflow.workflowruntime.domain.NotificationOutbox;
import com.campusworkflow.workflowruntime.domain.UserNotification;
import com.campusworkflow.workflowruntime.infrastructure.NotificationOutboxMapper;
import com.campusworkflow.workflowruntime.infrastructure.UserNotificationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
@Service public class NotificationService {
 private final UserNotificationMapper notifications; private final NotificationOutboxMapper outbox;
 public NotificationService(UserNotificationMapper notifications,NotificationOutboxMapper outbox){this.notifications=notifications;this.outbox=outbox;}
 @Transactional public void create(String eventKey,Long recipient,String type,String title,String body,String refType,Long refId){
  UserNotification n=new UserNotification();n.setRecipientUserId(recipient);n.setEventKey(eventKey);n.setNotificationType(type);n.setTitle(title);n.setBody(body);n.setReferenceType(refType);n.setReferenceId(refId);n.setCreatedAt(LocalDateTime.now());notifications.insert(n);
  NotificationOutbox e=new NotificationOutbox();e.setEventKey(eventKey);e.setNotificationId(n.getId());e.setEventType(type);e.setPayloadJson("{\"notificationId\":"+n.getId()+",\"recipientUserId\":"+recipient+"}");e.setStatus("PENDING");e.setAttempts(0);e.setNextAttemptAt(LocalDateTime.now());e.setCreatedAt(LocalDateTime.now());outbox.insert(e);
 }
}
