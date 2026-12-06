package com.linkgather.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.community.entity.Follow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FollowMapper extends BaseMapper<Follow> {

    @Select("SELECT COUNT(*) FROM t_follow WHERE follow_user_id = #{userId}")
    long countFollowers(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM t_follow WHERE user_id = #{userId}")
    long countFollowing(@Param("userId") Long userId);
}
