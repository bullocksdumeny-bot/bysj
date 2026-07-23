package com.campusworkflow.workflowruntime.infrastructure;
import com.baomidou.mybatisplus.core.mapper.BaseMapper; import com.campusworkflow.workflowruntime.domain.NotificationOutbox; import org.apache.ibatis.annotations.Mapper; import org.apache.ibatis.annotations.Select; import java.util.List;
@Mapper public interface NotificationOutboxMapper extends BaseMapper<NotificationOutbox> { @Select("SELECT * FROM notification_outbox WHERE status='PENDING' AND next_attempt_at<=CURRENT_TIMESTAMP(6) ORDER BY id LIMIT 100") List<NotificationOutbox> pending(); }
