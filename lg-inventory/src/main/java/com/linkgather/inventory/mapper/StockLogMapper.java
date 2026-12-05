package com.linkgather.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.inventory.entity.StockLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface StockLogMapper extends BaseMapper<StockLog> {

    @Select("SELECT COALESCE(SUM(delta), 0) FROM t_stock_log WHERE activity_id = #{activityId} AND sku_id = #{skuId}")
    int sumDelta(@Param("activityId") Long activityId, @Param("skuId") Long skuId);

    @Select("SELECT COUNT(*) FROM t_stock_log WHERE order_no = #{orderNo} AND type = #{type}")
    int countByOrderAndType(@Param("orderNo") String orderNo, @Param("type") String type);
}
