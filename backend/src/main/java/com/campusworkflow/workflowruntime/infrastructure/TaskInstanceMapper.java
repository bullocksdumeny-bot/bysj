package com.campusworkflow.workflowruntime.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.workflowruntime.domain.TaskInstance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface TaskInstanceMapper extends BaseMapper<TaskInstance> {
    @Select("SELECT * FROM task_instance WHERE id = #{id} FOR UPDATE")
    TaskInstance selectForUpdate(@Param("id") Long id);

    @Update("""
            UPDATE task_instance SET status=#{status}, result_comment=#{comment},
                handled_at=CURRENT_TIMESTAMP(6), version=version+1
            WHERE id=#{id} AND assignee_user_id=#{assigneeId} AND status='PENDING'
            """)
    int completePending(@Param("id") Long id, @Param("assigneeId") Long assigneeId,
                        @Param("status") String status, @Param("comment") String comment);

    @Update("""
            UPDATE task_instance SET status='CANCELLED', handled_at=CURRENT_TIMESTAMP(6), version=version+1
            WHERE process_instance_id=#{instanceId} AND round_number < #{newRound} AND status='PENDING'
            """)
    int cancelPendingBeforeRound(@Param("instanceId") Long instanceId, @Param("newRound") int newRound);

    @Update("UPDATE task_instance SET actual_assignee_user_id=#{target}, assignee_user_id=#{target}, version=version+1 WHERE id=#{id} AND status='PENDING'")
    int transferPending(@Param("id") Long id, @Param("target") Long target);

    @Update("UPDATE task_instance SET status='OVERDUE', overdue_at=CURRENT_TIMESTAMP(6), version=version+1 WHERE status='PENDING' AND due_at IS NOT NULL AND due_at<CURRENT_TIMESTAMP(6)")
    int markOverdue();
}
