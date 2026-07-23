package com.campusworkflow.workflowruntime.infrastructure;
import com.baomidou.mybatisplus.core.mapper.BaseMapper; import com.campusworkflow.workflowruntime.domain.UserNotification; import org.apache.ibatis.annotations.Mapper; import org.apache.ibatis.annotations.Update;
@Mapper public interface UserNotificationMapper extends BaseMapper<UserNotification> { @Update("UPDATE user_notification SET read_at=CURRENT_TIMESTAMP(6) WHERE id=#{id} AND recipient_user_id=#{userId} AND read_at IS NULL") int markRead(Long id, Long userId); }
