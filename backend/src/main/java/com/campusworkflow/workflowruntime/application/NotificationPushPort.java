package com.campusworkflow.workflowruntime.application;
import com.campusworkflow.workflowruntime.domain.NotificationOutbox;
public interface NotificationPushPort { void push(NotificationOutbox event) throws Exception; }
