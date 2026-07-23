package com.campusworkflow.workflowruntime.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusworkflow.audit.application.AuditService;
import com.campusworkflow.audit.domain.AuditAction;
import com.campusworkflow.audit.domain.AuditResult;
import com.campusworkflow.common.api.ErrorCode;
import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.form.application.FormSchemaCodec;
import com.campusworkflow.form.application.FormRevisionService;
import com.campusworkflow.form.domain.FormInstance;
import com.campusworkflow.form.domain.FormInstanceRevision;
import com.campusworkflow.form.domain.FormSubmissionType;
import com.campusworkflow.form.domain.FormVersion;
import com.campusworkflow.form.infrastructure.FormInstanceMapper;
import com.campusworkflow.form.infrastructure.FormVersionMapper;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.form.validation.FormDataValidator;
import com.campusworkflow.form.validation.FormSubmissionValidationException;
import com.campusworkflow.identity.assignee.AssigneeContext;
import com.campusworkflow.identity.assignee.AssigneeResolutionService;
import com.campusworkflow.identity.assignee.AssigneeRule;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowdesign.application.ProcessDslCodec;
import com.campusworkflow.workflowdesign.domain.ProcessVersion;
import com.campusworkflow.workflowdesign.domain.WorkflowDefinition;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.dsl.ProcessEdge;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import com.campusworkflow.workflowdesign.infrastructure.ProcessVersionMapper;
import com.campusworkflow.workflowdesign.infrastructure.WorkflowDefinitionMapper;
import com.campusworkflow.workflowruntime.api.RuntimeRequests;
import com.campusworkflow.workflowruntime.api.RuntimeViews;
import com.campusworkflow.workflowruntime.domain.CcNotification;
import com.campusworkflow.workflowruntime.domain.ProcessInstance;
import com.campusworkflow.workflowruntime.domain.ProcessInstanceStatus;
import com.campusworkflow.workflowruntime.domain.TaskAction;
import com.campusworkflow.workflowruntime.domain.TaskInstance;
import com.campusworkflow.workflowruntime.domain.TaskStatus;
import com.campusworkflow.workflowruntime.domain.TaskAssignmentMode;
import com.campusworkflow.workflowruntime.domain.TransitionHistory;
import com.campusworkflow.workflowruntime.infrastructure.CcNotificationMapper;
import com.campusworkflow.workflowruntime.infrastructure.ProcessInstanceMapper;
import com.campusworkflow.workflowruntime.infrastructure.TaskInstanceMapper;
import com.campusworkflow.workflowruntime.infrastructure.TransitionHistoryMapper;
import com.campusworkflow.workflowruntime.infrastructure.UserDelegationMapper;
import com.campusworkflow.workflowruntime.domain.UserDelegation;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.TextNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class WorkflowRuntimeService {
    private final WorkflowDefinitionMapper definitionMapper;
    private final ProcessVersionMapper processVersionMapper;
    private final FormVersionMapper formVersionMapper;
    private final FormInstanceMapper formInstanceMapper;
    private final ProcessInstanceMapper instanceMapper;
    private final TaskInstanceMapper taskMapper;
    private final TransitionHistoryMapper historyMapper;
    private final CcNotificationMapper notificationMapper;
    private final ProcessDslCodec dslCodec;
    private final FormSchemaCodec schemaCodec;
    private final FormDataValidator formDataValidator;
    private final AssigneeResolutionService assigneeResolution;
    private final RuntimeConditionEvaluator conditionEvaluator;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;
    private final FormRevisionService revisionService;
    private final UserDelegationMapper delegationMapper;
    private final NotificationService notificationService;

    public WorkflowRuntimeService(WorkflowDefinitionMapper definitionMapper,
                                  ProcessVersionMapper processVersionMapper,
                                  FormVersionMapper formVersionMapper,
                                  FormInstanceMapper formInstanceMapper,
                                  ProcessInstanceMapper instanceMapper,
                                  TaskInstanceMapper taskMapper,
                                  TransitionHistoryMapper historyMapper,
                                  CcNotificationMapper notificationMapper,
                                  ProcessDslCodec dslCodec, FormSchemaCodec schemaCodec,
                                  FormDataValidator formDataValidator,
                                  AssigneeResolutionService assigneeResolution,
                                  RuntimeConditionEvaluator conditionEvaluator,
                                  ObjectMapper objectMapper, AuditService auditService,
                                  FormRevisionService revisionService, UserDelegationMapper delegationMapper, NotificationService notificationService) {
        this.definitionMapper = definitionMapper;
        this.processVersionMapper = processVersionMapper;
        this.formVersionMapper = formVersionMapper;
        this.formInstanceMapper = formInstanceMapper;
        this.instanceMapper = instanceMapper;
        this.taskMapper = taskMapper;
        this.historyMapper = historyMapper;
        this.notificationMapper = notificationMapper;
        this.dslCodec = dslCodec;
        this.schemaCodec = schemaCodec;
        this.formDataValidator = formDataValidator;
        this.assigneeResolution = assigneeResolution;
        this.conditionEvaluator = conditionEvaluator;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
        this.revisionService = revisionService;
        this.delegationMapper = delegationMapper;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<RuntimeViews.PublishedProcess> publishedProcesses() {
        return definitionMapper.selectList(new LambdaQueryWrapper<WorkflowDefinition>()
                        .isNotNull(WorkflowDefinition::getActiveVersionId)
                        .orderByAsc(WorkflowDefinition::getName))
                .stream().map(definition -> {
                    ProcessVersion version = processVersionMapper.selectById(definition.getActiveVersionId());
                    FormVersion formVersion = formVersionMapper.selectById(version.getFormVersionId());
                    return new RuntimeViews.PublishedProcess(definition.getId(), version.getId(),
                            version.getVersionNo(), definition.getCode(), definition.getName(),
                            definition.getDescription(), version.getFormVersionId(),
                            schemaCodec.read(formVersion.getSchemaJson()));
                }).toList();
    }

    @Transactional
    public RuntimeViews.Instance start(Long definitionId, RuntimeRequests.Start request,
                                       AuthenticatedUser applicant) {
        WorkflowDefinition definition = definitionMapper.selectById(definitionId);
        if (definition == null || definition.getActiveVersionId() == null
                || !"PUBLISHED".equals(definition.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Published process not found");
        }
        ProcessVersion processVersion = processVersionMapper.selectById(definition.getActiveVersionId());
        if (processVersion == null || (processVersion.getLifecycleStatus() != null && !"PUBLISHED".equals(processVersion.getLifecycleStatus()))) {
            throw new BusinessException(ErrorCode.CONFLICT, "Published process version is disabled");
        }
        FormVersion formVersion = formVersionMapper.selectById(processVersion.getFormVersionId());
        FormSchema schema = schemaCodec.read(formVersion.getSchemaJson());
        var validation = formDataValidator.validate(schema, request.data(), applicant.id());
        if (!validation.valid()) throw new FormSubmissionValidationException(validation.errors());

        FormInstance form = new FormInstance();
        form.setFormDefinitionId(formVersion.getFormDefinitionId());
        form.setFormVersionId(formVersion.getId());
        form.setApplicantUserId(applicant.id());
        form.setSubmittedAt(LocalDateTime.now());
        formInstanceMapper.insert(form);
        FormInstanceRevision revision = revisionService.create(form.getId(), formVersion.getId(), 1,
                FormSubmissionType.INITIAL, null, write(validation.normalizedData()), applicant.id());
        form.setCurrentRevisionId(revision.getId());
        formInstanceMapper.updateById(form);

        ProcessInstance instance = new ProcessInstance();
        instance.setProcessDefinitionId(definition.getId());
        instance.setProcessVersionId(processVersion.getId());
        instance.setFormInstanceId(form.getId());
        instance.setFormVersionId(formVersion.getId());
        instance.setCurrentFormRevisionId(revision.getId());
        instance.setApplicantUserId(applicant.id());
        instance.setCurrentRound(1);
        instance.setStatus(ProcessInstanceStatus.RUNNING.name());
        instance.setStartedAt(LocalDateTime.now());
        instance.setVersion(0);
        instanceMapper.insert(instance);
        ProcessDsl dsl = dslCodec.read(processVersion.getDslJson());
        ProcessNode start = dsl.nodes().stream().filter(node -> node.type() == ProcessNodeType.START)
                .findFirst().orElseThrow();
        history(instance, null, "INSTANCE_STARTED", null, start.id(), applicant.id(),
                Map.of("processVersionId", processVersion.getId(), "formVersionId", formVersion.getId()));
        advance(instance, dsl, start.id(), applicant.id());
        auditService.recordCurrent(AuditAction.CREATE, "PROCESS_INSTANCE", instance.getId().toString(),
                AuditResult.SUCCESS, "Started process without logging form data");
        return view(instance, applicant);
    }

    @Transactional
    public RuntimeViews.Instance handleTask(Long taskId, RuntimeRequests.HandleTask request,
                                            AuthenticatedUser actor) {
        TaskInstance task = taskMapper.selectForUpdate(taskId);
        if (task == null) throw new BusinessException(ErrorCode.NOT_FOUND, "Task not found");
        if (!actor.id().equals(task.getAssigneeUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.message());
        }
        if (!TaskStatus.PENDING.name().equals(task.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "Task was already handled");
        }
        ProcessInstance instance = instanceMapper.selectForUpdate(task.getProcessInstanceId());
        if (!ProcessInstanceStatus.RUNNING.name().equals(instance.getStatus())
                || !task.getNodeId().equals(instance.getCurrentNodeId())) {
            throw new BusinessException(ErrorCode.CONFLICT, "Process is no longer waiting at this task");
        }
        ProcessVersion version = processVersionMapper.selectById(instance.getProcessVersionId());
        ProcessDsl dsl = dslCodec.read(version.getDslJson());
        ProcessNode node = node(dsl, task.getNodeId());
        TaskStatus result = validateAction(node, request.action());
        if (taskMapper.completePending(taskId, actor.id(), result.name(), request.comment()) != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "Task was already handled");
        }
        history(instance, taskId, "TASK_" + result.name(), node.id(), null, actor.id(),
                Map.of("comment", request.comment() == null ? "" : request.comment()));
        if (result == TaskStatus.REJECTED) {
            terminal(instance, ProcessInstanceStatus.REJECTED, node.id(), actor.id());
        } else if (result == TaskStatus.RETURNED) {
            instance.setStatus(ProcessInstanceStatus.WAITING_RESUBMISSION.name());
            instance.setCurrentNodeId(null);
            instanceMapper.updateById(instance);
            history(instance, taskId, "WAITING_RESUBMISSION", node.id(), null, actor.id(), Map.of());
        } else {
            advanceFrom(instance, dsl, node.id(), actor.id());
        }
        auditService.recordCurrent(AuditAction.UPDATE, "TASK_INSTANCE", taskId.toString(),
                AuditResult.SUCCESS, "Handled task with action " + request.action());
        return view(instance, actor);
    }

    @Transactional
    public RuntimeViews.Instance resubmit(Long instanceId, RuntimeRequests.Resubmit request,
                                          AuthenticatedUser applicant) {
        ProcessInstance instance = instanceMapper.selectForUpdate(instanceId);
        if (instance == null) throw new BusinessException(ErrorCode.NOT_FOUND, "Process instance not found");
        if (!instance.getApplicantUserId().equals(applicant.id())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.message());
        }
        if (!ProcessInstanceStatus.WAITING_RESUBMISSION.name().equals(instance.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "Process is not waiting for applicant modification");
        }
        FormVersion formVersion = formVersionMapper.selectById(instance.getFormVersionId());
        var validation = formDataValidator.validate(schemaCodec.read(formVersion.getSchemaJson()),
                request.data(), applicant.id());
        if (!validation.valid()) throw new FormSubmissionValidationException(validation.errors());
        TaskInstance sourceTask = taskMapper.selectList(new LambdaQueryWrapper<TaskInstance>()
                        .eq(TaskInstance::getProcessInstanceId, instanceId)
                        .eq(TaskInstance::getRoundNumber, instance.getCurrentRound())
                        .eq(TaskInstance::getStatus, TaskStatus.RETURNED.name())
                        .orderByDesc(TaskInstance::getHandledAt))
                .stream().findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.CONFLICT, "Returned source task not found"));
        int newRound = instance.getCurrentRound() + 1;
        String dataJson = write(validation.normalizedData());
        FormInstanceRevision revision = revisionService.create(instance.getFormInstanceId(),
                instance.getFormVersionId(), newRound, FormSubmissionType.RESUBMISSION,
                sourceTask.getId(), dataJson, applicant.id());
        FormInstance form = formInstanceMapper.selectById(instance.getFormInstanceId());
        form.setCurrentRevisionId(revision.getId());
        formInstanceMapper.updateById(form);
        taskMapper.cancelPendingBeforeRound(instanceId, newRound);
        instance.setCurrentRound(newRound);
        instance.setCurrentFormRevisionId(revision.getId());
        instance.setStatus(ProcessInstanceStatus.RUNNING.name());
        instance.setCurrentNodeId(null);
        instanceMapper.updateById(instance);
        history(instance, sourceTask.getId(), "APPLICANT_RESUBMITTED", null, null, applicant.id(),
                Map.of("revisionId", revision.getId(), "sourceTaskId", sourceTask.getId()));
        ProcessVersion version = processVersionMapper.selectById(instance.getProcessVersionId());
        ProcessDsl dsl = dslCodec.read(version.getDslJson());
        ProcessNode start = dsl.nodes().stream().filter(node -> node.type() == ProcessNodeType.START)
                .findFirst().orElseThrow();
        advance(instance, dsl, start.id(), applicant.id());
        auditService.recordCurrent(AuditAction.UPDATE, "PROCESS_INSTANCE", instanceId.toString(),
                AuditResult.SUCCESS, "Applicant resubmitted returned process without logging form data");
        return view(instance, applicant);
    }

    @Transactional
    public RuntimeViews.Instance retryAssignment(Long instanceId, AuthenticatedUser actor) {
        ProcessInstance instance = instanceMapper.selectForUpdate(instanceId);
        if (instance == null) throw new BusinessException(ErrorCode.NOT_FOUND, "Process instance not found");
        if (!ProcessInstanceStatus.WAITING_ASSIGNMENT.name().equals(instance.getStatus()))
            throw new BusinessException(ErrorCode.CONFLICT, "Process is not waiting for assignment");
        if (!actor.permissions().contains("workflow:review") && !actor.permissions().contains("workflow:task:handle"))
            throw new BusinessException(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.message());
        ProcessVersion version = processVersionMapper.selectById(instance.getProcessVersionId());
        ProcessNode node = node(dslCodec.read(version.getDslJson()), instance.getCurrentNodeId());
        waitAtHuman(instance, node, actor.id());
        return view(instance, actor);
    }

    @Transactional(readOnly = true)
    public List<RuntimeViews.Task> myTasks(AuthenticatedUser actor) {
        return taskMapper.selectList(new LambdaQueryWrapper<TaskInstance>()
                        .eq(TaskInstance::getAssigneeUserId, actor.id())
                        .eq(TaskInstance::getStatus, TaskStatus.PENDING.name())
                        .orderByAsc(TaskInstance::getCreatedAt))
                .stream().map(task -> {
                    ProcessInstance instance = instanceMapper.selectById(task.getProcessInstanceId());
                    WorkflowDefinition definition = definitionMapper.selectById(instance.getProcessDefinitionId());
                    return new RuntimeViews.Task(task.getId(), task.getProcessInstanceId(), task.getRoundNumber(),
                            definition.getName(),
                            task.getNodeId(), task.getAssigneeUserId(), task.getNodeName(), task.getNodeType(), task.getStatus(),
                            task.getCreatedAt());
                }).toList();
    }

    @Transactional(readOnly = true)
    public List<RuntimeViews.Instance> mine(AuthenticatedUser actor) {
        return instanceMapper.selectList(new LambdaQueryWrapper<ProcessInstance>()
                        .eq(ProcessInstance::getApplicantUserId, actor.id())
                        .orderByDesc(ProcessInstance::getStartedAt))
                .stream().map(instance -> view(instance, actor)).toList();
    }

    @Transactional(readOnly = true)
    public RuntimeViews.Instance get(Long id, AuthenticatedUser actor) {
        ProcessInstance instance = instanceMapper.selectById(id);
        if (instance == null) throw new BusinessException(ErrorCode.NOT_FOUND, "Process instance not found");
        boolean participant = instance.getApplicantUserId().equals(actor.id())
                || taskMapper.selectCount(new LambdaQueryWrapper<TaskInstance>()
                .eq(TaskInstance::getProcessInstanceId, id)
                .eq(TaskInstance::getAssigneeUserId, actor.id())) > 0;
        if (!participant && !actor.permissions().contains("workflow:review")) {
            throw new BusinessException(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.message());
        }
        return view(instance, actor);
    }

    private void advanceFrom(ProcessInstance instance, ProcessDsl dsl, String nodeId, Long actorId) {
        ProcessEdge edge = dsl.safeEdges().stream().filter(candidate -> candidate.sourceNodeId().equals(nodeId))
                .findFirst().orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REQUEST, "Node has no exit"));
        advance(instance, dsl, edge.targetNodeId(), actorId);
    }

    private void advance(ProcessInstance instance, ProcessDsl dsl, String initialNodeId, Long actorId) {
        String current = initialNodeId;
        for (int step = 0; step <= dsl.nodes().size(); step++) {
            ProcessNode node = node(dsl, current);
            instance.setCurrentNodeId(node.id());
            if (node.type() == ProcessNodeType.APPROVAL || node.type() == ProcessNodeType.ACTION) {
                waitAtHuman(instance, node, actorId);
                return;
            }
            if (node.type() == ProcessNodeType.END) {
                terminal(instance, ProcessInstanceStatus.COMPLETED, node.id(), actorId);
                return;
            }
            if (node.type() == ProcessNodeType.CC) {
                notifyCc(instance, node);
            }
            ProcessEdge selected;
            if (node.type() == ProcessNodeType.CONDITION) {
                selected = selectCondition(instance, dsl, node, actorId);
            } else {
                selected = dsl.safeEdges().stream().filter(edge -> edge.sourceNodeId().equals(node.id()))
                        .findFirst().orElseThrow();
            }
            history(instance, null, "AUTO_TRANSITION", node.id(), selected.targetNodeId(), actorId, Map.of());
            current = selected.targetNodeId();
        }
        throw new BusinessException(ErrorCode.CONFLICT, "Automatic transition exceeded DAG node limit");
    }

    private ProcessEdge selectCondition(ProcessInstance instance, ProcessDsl dsl, ProcessNode node, Long actorId) {
        List<ProcessEdge> outgoing = dsl.safeEdges().stream()
                .filter(edge -> edge.sourceNodeId().equals(node.id())).toList();
        ProcessEdge fallback = null;
        Map<String, JsonNode> data = read(revisionService.required(
                instance.getCurrentFormRevisionId()).getDataJson());
        for (ProcessEdge edge : outgoing) {
            if (edge.defaultBranch()) {
                fallback = edge;
                continue;
            }
            ConditionEvaluation evaluation = conditionEvaluator.evaluate(edge.condition(), data);
            history(instance, null, "CONDITION_EVALUATED", node.id(),
                    evaluation.result() ? edge.targetNodeId() : null, actorId, evaluation);
            if (evaluation.result()) return edge;
        }
        if (fallback == null) throw new BusinessException(ErrorCode.CONFLICT, "No condition branch matched");
        history(instance, null, "CONDITION_DEFAULT_SELECTED", node.id(), fallback.targetNodeId(), actorId, Map.of());
        return fallback;
    }

    private void waitAtHuman(ProcessInstance instance, ProcessNode node, Long actorId) {
        List<Long> assignees = assigneeResolution.resolveTask(
                new AssigneeRule(node.assigneeRule().type(), node.assigneeRule().value()),
                new AssigneeContext(instance.getApplicantUserId()), node.type());
        if (assignees.isEmpty()) {
            instance.setStatus(ProcessInstanceStatus.WAITING_ASSIGNMENT.name());
            instance.setCurrentNodeId(node.id());
            instanceMapper.updateById(instance);
            history(instance, null, "WAITING_ASSIGNMENT", null, node.id(), actorId,
                    Map.of("reason", "NO_ELIGIBLE_ASSIGNEE", "nodeId", node.id()));
            return;
        }
        Long originalAssignee = assignees.get(0);
        UserDelegation delegation = delegationMapper.activeFor(originalAssignee, LocalDateTime.now());
        Long actualAssignee = delegation == null ? originalAssignee : delegation.getDelegateUserId();
        TaskInstance task = new TaskInstance();
        task.setProcessInstanceId(instance.getId());
        task.setRoundNumber(instance.getCurrentRound());
        task.setNodeId(node.id());
        task.setNodeName(node.name());
        task.setNodeType(node.type().name());
        task.setAssigneeUserId(actualAssignee);
        task.setOriginalAssigneeUserId(originalAssignee);
        task.setActualAssigneeUserId(actualAssignee);
        task.setStatus(TaskStatus.PENDING.name());
        task.setCreatedAt(LocalDateTime.now());
        if (node.timeLimitMinutes() != null) {
            task.setDueAt(LocalDateTime.now().plusMinutes(node.timeLimitMinutes()));
            task.setReminderAt(LocalDateTime.now().plusMinutes(Math.max(1, node.timeLimitMinutes() / 2)));
        }
        task.setVersion(0);
        taskMapper.insert(task);
        instance.setStatus(ProcessInstanceStatus.RUNNING.name());
        instance.setCurrentNodeId(node.id());
        instanceMapper.updateById(instance);
        history(instance, task.getId(), "TASK_CREATED", null, node.id(), actorId,
                Map.of("assigneeUserId", actualAssignee, "originalAssigneeUserId", originalAssignee,
                        "assignmentMode", TaskAssignmentMode.SINGLE_DETERMINISTIC.name()));
    }

    private void notifyCc(ProcessInstance instance, ProcessNode node) {
        if (node.assigneeRule() == null) return;
        List<Long> recipients = assigneeResolution.resolveCc(
                new AssigneeRule(node.assigneeRule().type(), node.assigneeRule().value()),
                new AssigneeContext(instance.getApplicantUserId()));
        for (Long recipient : recipients) {
            CcNotification notification = new CcNotification();
            notification.setProcessInstanceId(instance.getId());
            notification.setRoundNumber(instance.getCurrentRound());
            notification.setNodeId(node.id());
            notification.setRecipientUserId(recipient);
            notificationMapper.insert(notification);
            notificationService.create("CC:" + instance.getId() + ":" + instance.getCurrentRound() + ":" + node.id() + ":" + recipient,
                    recipient, "CC", "流程抄送", "您收到一条流程抄送", "PROCESS_INSTANCE", instance.getId());
        }
    }

    private TaskStatus validateAction(ProcessNode node, TaskAction action) {
        if (node.type() == ProcessNodeType.ACTION) {
            if (action != TaskAction.COMPLETE) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "ACTION tasks only support COMPLETE");
            }
            return TaskStatus.COMPLETED;
        }
        if (node.type() != ProcessNodeType.APPROVAL || action == TaskAction.COMPLETE) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Unsupported task action");
        }
        return switch (action) {
            case APPROVE -> TaskStatus.APPROVED;
            case REJECT -> TaskStatus.REJECTED;
            case RETURN_FOR_MODIFICATION -> TaskStatus.RETURNED;
            default -> throw new BusinessException(ErrorCode.INVALID_REQUEST, "Unsupported task action");
        };
    }

    private void terminal(ProcessInstance instance, ProcessInstanceStatus status, String nodeId, Long actorId) {
        instance.setStatus(status.name());
        instance.setCurrentNodeId(nodeId);
        instance.setCompletedAt(LocalDateTime.now());
        instanceMapper.updateById(instance);
        history(instance, null, "INSTANCE_" + status.name(), null, nodeId, actorId, Map.of());
    }

    private ProcessNode node(ProcessDsl dsl, String id) {
        return dsl.nodes().stream().filter(node -> node.id().equals(id)).findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.CONFLICT, "Process snapshot node not found"));
    }

    private void history(ProcessInstance instance, Long taskId, String event, String from, String to,
                         Long actorId, Object detail) {
        TransitionHistory history = new TransitionHistory();
        history.setProcessInstanceId(instance.getId());
        history.setRoundNumber(instance.getCurrentRound());
        history.setTaskInstanceId(taskId);
        history.setEventType(event);
        history.setFromNodeId(from);
        history.setToNodeId(to);
        history.setActorUserId(actorId);
        history.setDetailJson(write(detail));
        history.setOccurredAt(LocalDateTime.now());
        historyMapper.insert(history);
    }

    private RuntimeViews.Instance view(ProcessInstance instance, AuthenticatedUser actor) {
        ProcessVersion version = processVersionMapper.selectById(instance.getProcessVersionId());
        ProcessDsl dsl = dslCodec.read(version.getDslJson());
        WorkflowDefinition definition = definitionMapper.selectById(instance.getProcessDefinitionId());
        String currentName = instance.getCurrentNodeId() == null ? null
                : dsl.nodes().stream().filter(node -> node.id().equals(instance.getCurrentNodeId()))
                .map(ProcessNode::name).findFirst().orElse(instance.getCurrentNodeId());
        FormVersion formVersion = formVersionMapper.selectById(instance.getFormVersionId());
        FormSchema formSchema = schemaCodec.read(formVersion.getSchemaJson());
        boolean sensitiveAllowed = actor.permissions().contains("form:data:sensitive");
        FormInstanceRevision currentRevision = revisionService.required(instance.getCurrentFormRevisionId());
        Map<String, JsonNode> safeData = maskedData(read(currentRevision.getDataJson()), formSchema, sensitiveAllowed);
        List<RuntimeViews.FormRevision> formRevisions = revisionService.revisions(instance.getFormInstanceId())
                .stream().map(revision -> new RuntimeViews.FormRevision(revision.getId(),
                        revision.getRevisionNumber(), revision.getSubmissionType(), revision.getSourceTaskId(),
                        revision.getFormVersionId(), revision.getCreatedBy(), revision.getCreatedAt(),
                        revision.getChecksum(), maskedData(read(revision.getDataJson()), formSchema, sensitiveAllowed)))
                .toList();
        List<RuntimeViews.History> history = historyMapper.selectList(
                        new LambdaQueryWrapper<TransitionHistory>()
                                .eq(TransitionHistory::getProcessInstanceId, instance.getId())
                                .orderByAsc(TransitionHistory::getOccurredAt)
                                .orderByAsc(TransitionHistory::getId))
                .stream().map(item -> new RuntimeViews.History(item.getId(), item.getRoundNumber(),
                        item.getTaskInstanceId(),
                        item.getEventType(), item.getFromNodeId(), item.getToNodeId(),
                        item.getActorUserId(), maskedDetail(readNode(item.getDetailJson()), formSchema, sensitiveAllowed),
                        item.getOccurredAt())).toList();
        return new RuntimeViews.Instance(instance.getId(), instance.getProcessDefinitionId(),
                instance.getProcessVersionId(), version.getVersionNo(), instance.getFormVersionId(),
                instance.getApplicantUserId(), instance.getCurrentRound(), instance.getCurrentFormRevisionId(),
                definition.getName(), instance.getStatus(),
                instance.getCurrentNodeId(), currentName, safeData,
                instance.getStartedAt(), instance.getCompletedAt(), formRevisions, history);
    }

    private Map<String, JsonNode> maskedData(Map<String, JsonNode> data, FormSchema schema, boolean sensitiveAllowed) {
        Map<String, JsonNode> safe = new LinkedHashMap<>(data);
        schema.fields().forEach(field -> {
            if (safe.containsKey(field.stableKey())
                    && (field.masked() || (field.sensitive() && !sensitiveAllowed))) {
                safe.put(field.stableKey(), TextNode.valueOf("******"));
            }
        });
        return Map.copyOf(safe);
    }

    private JsonNode maskedDetail(JsonNode detail, FormSchema schema, boolean sensitiveAllowed) {
        if (!(detail instanceof ObjectNode object) || !object.has("fieldKey")) return detail;
        String key = object.path("fieldKey").asText();
        boolean mask = schema.fields().stream().filter(field -> field.stableKey().equals(key))
                .anyMatch(field -> field.masked() || (field.sensitive() && !sensitiveAllowed));
        if (!mask) return detail;
        ObjectNode copy = object.deepCopy();
        copy.set("actualValue", TextNode.valueOf("******"));
        return copy;
    }

    private String write(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Could not serialize runtime fact", exception); }
    }

    private Map<String, JsonNode> read(String json) {
        try { return objectMapper.readValue(json, new TypeReference<>() { }); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Stored form snapshot is invalid", exception); }
    }

    private JsonNode readNode(String json) {
        try { return objectMapper.readTree(json); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Stored transition detail is invalid", exception); }
    }
}
