package com.linkgather.marketing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.marketing.entity.GroupActivity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface GroupActivityMapper extends BaseMapper<GroupActivity> {

    @Select("SELECT * FROM t_group_activity WHERE status = 1 AND end_time <= #{now}")
    List<GroupActivity> selectExpired(@Param("now") LocalDateTime now);

    @Update("UPDATE t_group_activity SET status = 2 WHERE id = #{id} AND status = 1")
    int endActivity(@Param("id") Long id);

    @Update("UPDATE t_group_activity SET status = 3 WHERE id = #{id} AND status IN (0, 1)")
    int stopActivity(@Param("id") Long id);

    @Select("SELECT * FROM t_group_activity WHERE status IN (0, 1) AND end_time > #{now}")
    List<GroupActivity> selectJoinable(@Param("now") LocalDateTime now);
}
