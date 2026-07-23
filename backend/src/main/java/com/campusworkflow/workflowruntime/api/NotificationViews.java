package com.campusworkflow.workflowruntime.api;
import java.time.LocalDateTime;
public record NotificationViews(Long id,String type,String title,String body,Long referenceId,LocalDateTime createdAt,LocalDateTime readAt) {}
