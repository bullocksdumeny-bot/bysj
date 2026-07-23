package com.campusworkflow.workflowruntime.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusworkflow.common.api.ErrorCode;
import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.identity.assignee.AssigneeContext;
import com.campusworkflow.identity.assignee.AssigneeResolutionService;
import com.campusworkflow.identity.assignee.AssigneeRule;
import com.campusworkflow.identity.domain.User;
import com.campusworkflow.identity.infrastructure.UserMapper;
import com.campusworkflow.identity.security.AuthenticatedUser;
import com.campusworkflow.workflowdesign.application.ProcessDslCodec;
import com.campusworkflow.workflowdesign.domain.ProcessVersion;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.infrastructure.ProcessVersionMapper;
import com.campusworkflow.workflowruntime.api.RuntimeViews;
import com.campusworkflow.workflowruntime.api.TaskCenterRequests;
import com.campusworkflow.workflowruntime.domain.TaskInstance;
import com.campusworkflow.workflowruntime.domain.TaskOperation;
import com.campusworkflow.workflowruntime.domain.UserDelegation;
import com.campusworkflow.workflowruntime.infrastructure.ProcessInstanceMapper;
import com.campusworkflow.workflowruntime.infrastructure.TaskInstanceMapper;
import com.campusworkflow.workflowruntime.infrastructure.TaskOperationMapper;
import com.campusworkflow.workflowruntime.infrastructure.UserDelegationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class TaskCenterService {
 private final TaskInstanceMapper tasks; private final ProcessInstanceMapper instances; private final UserMapper users; private final ProcessVersionMapper versions; private final ProcessDslCodec codec; private final AssigneeResolutionService assignees; private final TaskOperationMapper operations; private final UserDelegationMapper delegations;
 public TaskCenterService(TaskInstanceMapper tasks, ProcessInstanceMapper instances, UserMapper users, ProcessVersionMapper versions, ProcessDslCodec codec, AssigneeResolutionService assignees, TaskOperationMapper operations, UserDelegationMapper delegations){this.tasks=tasks;this.instances=instances;this.users=users;this.versions=versions;this.codec=codec;this.assignees=assignees;this.operations=operations;this.delegations=delegations;}
 @Transactional(readOnly=true) public Page<RuntimeViews.Task> page(String box,int page,int size,AuthenticatedUser actor){
   Page<TaskInstance> p=new Page<>(Math.max(1,page),Math.min(100,Math.max(1,size))); var q=new LambdaQueryWrapper<TaskInstance>();
   if("TODO".equalsIgnoreCase(box)) q.eq(TaskInstance::getActualAssigneeUserId,actor.id()).eq(TaskInstance::getStatus,"PENDING");
   else if("DONE".equalsIgnoreCase(box)) q.eq(TaskInstance::getActualAssigneeUserId,actor.id()).in(TaskInstance::getStatus,List.of("APPROVED","REJECTED","RETURNED","COMPLETED","CANCELLED","OVERDUE"));
   else if("COMPLETED".equalsIgnoreCase(box)) q.eq(TaskInstance::getActualAssigneeUserId,actor.id()).eq(TaskInstance::getStatus,"COMPLETED");
   else if("OVERDUE".equalsIgnoreCase(box)) q.eq(TaskInstance::getActualAssigneeUserId,actor.id()).in(TaskInstance::getStatus,List.of("OVERDUE")).or().eq(TaskInstance::getActualAssigneeUserId,actor.id()).lt(TaskInstance::getDueAt,LocalDateTime.now());
   else if("STARTED".equalsIgnoreCase(box)) { q.inSql(TaskInstance::getProcessInstanceId,"SELECT id FROM process_instance WHERE applicant_user_id="+actor.id()); }
   else if("CC".equalsIgnoreCase(box)) { q.inSql(TaskInstance::getProcessInstanceId,"SELECT process_instance_id FROM cc_notification WHERE recipient_user_id="+actor.id()); }
   else throw new BusinessException(ErrorCode.INVALID_REQUEST,"Unknown task center box");
   q.orderByDesc(TaskInstance::getCreatedAt); Page<TaskInstance> rows=tasks.selectPage(p,q);
   Page<RuntimeViews.Task> result=new Page<>(rows.getCurrent(),rows.getSize(),rows.getTotal());
   result.setRecords(rows.getRecords().stream().map(t -> new RuntimeViews.Task(t.getId(),t.getProcessInstanceId(),t.getRoundNumber(),"",t.getNodeId(),t.getAssigneeUserId(),t.getNodeName(),t.getNodeType(),t.getStatus(),t.getCreatedAt())).toList());
   return result;
 }
 @Transactional public void transfer(Long id,TaskCenterRequests.Transfer req,AuthenticatedUser actor){
   TaskInstance t=locked(id); if(!t.getActualAssigneeUserId().equals(actor.id())) throw new BusinessException(ErrorCode.FORBIDDEN,"Only current assignee can transfer");
   User target=users.selectById(req.targetUserId()); if(target==null||!Boolean.TRUE.equals(target.getEnabled())) throw new BusinessException(ErrorCode.CONFLICT,"Target user is disabled");
   var pi=instances.selectById(t.getProcessInstanceId()); ProcessVersion v=versions.selectById(pi.getProcessVersionId()); ProcessNode n=codec.read(v.getDslJson()).nodes().stream().filter(x->x.id().equals(t.getNodeId())).findFirst().orElseThrow();
   List<Long> candidates=assignees.resolveTask(new AssigneeRule(n.assigneeRule().type(),n.assigneeRule().value()),new AssigneeContext(pi.getApplicantUserId()),n.type()); if(!candidates.contains(req.targetUserId())) throw new BusinessException(ErrorCode.FORBIDDEN,"Target is not a legal candidate");
   if(tasks.transferPending(id,req.targetUserId())!=1) throw new BusinessException(ErrorCode.CONFLICT,"Task is no longer pending"); operation(t,"TRANSFER",actor.id(),req.targetUserId(),req.reason());
 }
 @Transactional public void delegate(TaskCenterRequests.Delegation req,AuthenticatedUser actor){
   if(req.delegateUserId().equals(actor.id())||users.selectById(req.delegateUserId())==null||!users.selectById(req.delegateUserId()).getEnabled()) throw new BusinessException(ErrorCode.CONFLICT,"Invalid delegate");
   if(!req.endsAt().isAfter(req.startsAt())) throw new BusinessException(ErrorCode.INVALID_REQUEST,"Delegation end must be after start");
   UserDelegation reverse=delegations.selectOne(new LambdaQueryWrapper<UserDelegation>().eq(UserDelegation::getDelegatorUserId,req.delegateUserId()).eq(UserDelegation::getDelegateUserId,actor.id()).eq(UserDelegation::getEnabled,true).lt(UserDelegation::getStartsAt,req.endsAt()).gt(UserDelegation::getEndsAt,req.startsAt())); if(reverse!=null) throw new BusinessException(ErrorCode.CONFLICT,"Delegation would form a cycle");
   UserDelegation d=new UserDelegation(); d.setDelegatorUserId(actor.id());d.setDelegateUserId(req.delegateUserId());d.setStartsAt(req.startsAt());d.setEndsAt(req.endsAt());d.setReason(req.reason());d.setEnabled(true);delegations.insert(d);
 }
 @Transactional public void nudge(Long id,TaskCenterRequests.Nudge req,AuthenticatedUser actor){ TaskInstance t=locked(id); if(!t.getActualAssigneeUserId().equals(actor.id())) throw new BusinessException(ErrorCode.FORBIDDEN,"Only current assignee can nudge"); operation(t,"NUDGE",actor.id(),t.getActualAssigneeUserId(),req.reason()); }
 private TaskInstance locked(Long id){TaskInstance t=tasks.selectForUpdate(id);if(t==null)throw new BusinessException(ErrorCode.NOT_FOUND,"Task not found");return t;}
 private void operation(TaskInstance t,String type,Long actor,Long target,String reason){TaskOperation o=new TaskOperation();o.setTaskInstanceId(t.getId());o.setOperationType(type);o.setOriginalAssigneeUserId(t.getOriginalAssigneeUserId());o.setActualAssigneeUserId(target);o.setOperatorUserId(actor);o.setTargetUserId(target);o.setReason(reason);o.setOperatedAt(LocalDateTime.now());operations.insert(o);}
}
