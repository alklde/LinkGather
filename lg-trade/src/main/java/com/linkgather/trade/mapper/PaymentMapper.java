package com.linkgather.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.trade.entity.Payment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface PaymentMapper extends BaseMapper<Payment> {

    @Select("SELECT * FROM t_payment WHERE pay_no = #{payNo}")
    Payment selectByPayNo(@Param("payNo") String payNo);

    @Select("SELECT * FROM t_payment WHERE order_no = #{orderNo}")
    Payment selectByOrderNo(@Param("orderNo") String orderNo);

    @Update("UPDATE t_payment SET status = 1, callback_time = #{now} WHERE pay_no = #{payNo} AND status = 0")
    int markSuccess(@Param("payNo") String payNo, @Param("now") LocalDateTime now);
}
