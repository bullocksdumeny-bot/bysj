package com.campusworkflow.workflowruntime.application;
import com.campusworkflow.workflowruntime.domain.NotificationOutbox;
import org.springframework.stereotype.Component;
@Component public class NoopNotificationPushPort implements NotificationPushPort { public void push(NotificationOutbox event) { /* WebSocket adapter is deployment-specific; outbox remains queryable. */ } }
