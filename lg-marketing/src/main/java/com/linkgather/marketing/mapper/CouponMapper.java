package com.linkgather.marketing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.marketing.entity.Coupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CouponMapper extends BaseMapper<Coupon> {

    @Update("UPDATE t_coupon SET stock = stock - 1 WHERE id = #{id} AND stock > 0")
    int decrementStock(@Param("id") Long id);

    @Update("UPDATE t_coupon SET stock = stock + 1 WHERE id = #{id}")
    int incrementStock(@Param("id") Long id);
}
