package com.linkgather.settlement.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.settlement.entity.ReconcileRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ReconcileRecordMapper extends BaseMapper<ReconcileRecord> {

    @Select("SELECT * FROM t_reconcile_record WHERE activity_id = #{activityId} ORDER BY id DESC LIMIT #{limit}")
    List<ReconcileRecord> recentOfActivity(@Param("activityId") Long activityId, @Param("limit") int limit);
}
