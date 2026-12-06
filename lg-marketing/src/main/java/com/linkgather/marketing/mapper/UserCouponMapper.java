package com.linkgather.marketing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.marketing.entity.UserCoupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface UserCouponMapper extends BaseMapper<UserCoupon> {

    @Select("SELECT * FROM t_user_coupon WHERE order_no = #{orderNo} AND status = 1 LIMIT 1")
    UserCoupon selectUsedByOrderNo(@Param("orderNo") String orderNo);

    @Update("UPDATE t_user_coupon SET status = 0, order_no = NULL WHERE order_no = #{orderNo} AND status = 1")
    int releaseByOrderNo(@Param("orderNo") String orderNo);

    @Select("SELECT uc.* FROM t_user_coupon uc JOIN t_coupon c ON c.id = uc.coupon_id " +
            "WHERE uc.user_id = #{userId} AND uc.status = 0 AND uc.expire_time > NOW() " +
            "AND (c.shop_id IS NULL OR c.shop_id = #{shopId}) AND c.threshold <= #{amount} " +
            "AND c.status = 1 AND c.begin_time <= NOW() AND c.end_time > NOW() ORDER BY uc.id DESC")
    List<UserCoupon> selectAvailable(@Param("userId") Long userId, @Param("shopId") Long shopId,
                                     @Param("amount") java.math.BigDecimal amount);
}
