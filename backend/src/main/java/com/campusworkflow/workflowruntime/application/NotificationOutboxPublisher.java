package com.campusworkflow.workflowruntime.application;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.campusworkflow.workflowruntime.domain.NotificationOutbox;
import com.campusworkflow.workflowruntime.infrastructure.NotificationOutboxMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
@Component public class NotificationOutboxPublisher {
 private final NotificationOutboxMapper mapper; private final NotificationPushPort push;
 public NotificationOutboxPublisher(NotificationOutboxMapper mapper,NotificationPushPort push){this.mapper=mapper;this.push=push;}
 @Scheduled(fixedDelayString="${workflow.notification.scan-ms:5000}")
 public void publish(){for(NotificationOutbox e:mapper.pending()){try{push.push(e);mapper.update(null,new UpdateWrapper<NotificationOutbox>().eq("id",e.getId()).eq("status","PENDING").set("status","PUBLISHED").set("published_at",LocalDateTime.now()).set("attempts",e.getAttempts()+1));}catch(Exception ignored){mapper.update(null,new UpdateWrapper<NotificationOutbox>().eq("id",e.getId()).set("attempts",e.getAttempts()+1).set("next_attempt_at",LocalDateTime.now().plusMinutes(1)));}}}
}
