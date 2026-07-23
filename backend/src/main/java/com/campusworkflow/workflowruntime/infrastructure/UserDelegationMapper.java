package com.campusworkflow.workflowruntime.infrastructure;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.workflowruntime.domain.UserDelegation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.time.LocalDateTime;
@Mapper public interface UserDelegationMapper extends BaseMapper<UserDelegation> {
 @Select("SELECT * FROM user_delegation WHERE delegator_user_id=#{userId} AND delegate_user_id<>#{userId} AND enabled=TRUE AND starts_at<=#{at} AND ends_at>#{at} ORDER BY starts_at DESC LIMIT 1")
 UserDelegation activeFor(@Param("userId") Long userId,@Param("at") LocalDateTime at);
}
