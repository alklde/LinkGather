package com.linkgather.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.trade.entity.GroupInstance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface GroupInstanceMapper extends BaseMapper<GroupInstance> {

    @Select("SELECT * FROM t_group_instance WHERE activity_id = #{activityId} FOR UPDATE")
    GroupInstance selectByActivityIdForUpdate(@Param("activityId") Long activityId);

    @Select("SELECT * FROM t_group_instance WHERE activity_id = #{activityId}")
    GroupInstance selectByActivityId(@Param("activityId") Long activityId);

    @Update("UPDATE t_group_instance SET member_count = member_count + 1, version = version + 1 "
            + "WHERE id = #{id} AND status = 0")
    int incrementMembers(@Param("id") Long id);

    /** 退款成功时把成员数退回去：只对仍在拼团中的团生效，已成团/已解散的团保留历史人数。 */
    @Update("UPDATE t_group_instance SET member_count = member_count - 1, version = version + 1 "
            + "WHERE id = #{id} AND status = 0 AND member_count > 0")
    int decrementMembers(@Param("id") Long id);

    @Update("UPDATE t_group_instance SET status = 1, success_time = #{now}, version = version + 1 "
            + "WHERE id = #{id} AND status = 0")
    int markSuccess(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Update("UPDATE t_group_instance SET status = 2, dissolve_time = #{now}, version = version + 1 "
            + "WHERE id = #{id} AND status = 0")
    int markDissolved(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Select("SELECT * FROM t_group_instance WHERE status = 0 AND deadline <= #{now} ORDER BY deadline LIMIT #{limit}")
    List<GroupInstance> selectTimeout(@Param("now") LocalDateTime now, @Param("limit") int limit);
}
