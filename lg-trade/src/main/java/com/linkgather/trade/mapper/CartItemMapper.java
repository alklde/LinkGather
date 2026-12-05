package com.linkgather.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.trade.entity.CartItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface CartItemMapper extends BaseMapper<CartItem> {

    @Select("SELECT * FROM t_cart_item WHERE user_id = #{userId} ORDER BY id DESC")
    List<CartItem> selectByUser(@Param("userId") Long userId);

    @Select("SELECT * FROM t_cart_item WHERE user_id = #{userId} AND activity_id = #{activityId}")
    CartItem selectByUserAndActivity(@Param("userId") Long userId, @Param("activityId") Long activityId);
}
