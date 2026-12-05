package com.linkgather.fulfillment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.fulfillment.entity.PickupPoint;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PickupPointMapper extends BaseMapper<PickupPoint> {

    @Select("SELECT * FROM t_pickup_point WHERE shop_id = #{shopId} AND status = 1")
    List<PickupPoint> selectByShopId(@Param("shopId") Long shopId);
}
