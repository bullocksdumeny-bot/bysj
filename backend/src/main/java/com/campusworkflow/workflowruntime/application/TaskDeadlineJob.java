package com.campusworkflow.workflowruntime.application;
import com.campusworkflow.workflowruntime.infrastructure.TaskInstanceMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
@Component public class TaskDeadlineJob {
 private final TaskInstanceMapper tasks;
 public TaskDeadlineJob(TaskInstanceMapper tasks){this.tasks=tasks;}
 @Scheduled(fixedDelayString="${workflow.deadline.scan-ms:60000}")
 public void markOverdue(){tasks.markOverdue();}
}
