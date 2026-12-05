package com.linkgather.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.trade.entity.Refund;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface RefundMapper extends BaseMapper<Refund> {

    @Select("SELECT * FROM t_refund WHERE refund_no = #{refundNo}")
    Refund selectByRefundNo(@Param("refundNo") String refundNo);

    @Select("SELECT * FROM t_refund WHERE order_no = #{orderNo}")
    Refund selectByOrderNo(@Param("orderNo") String orderNo);

    /** CAS 审核：只有待审核状态能被流转，重复点击不会二次退款。 */
    @Update("UPDATE t_refund SET status = #{to}, audit_by = #{auditBy}, audit_time = #{now}, "
            + "update_time = #{now} WHERE refund_no = #{refundNo} AND status = #{from}")
    int markStatus(@Param("refundNo") String refundNo,
                   @Param("from") int from,
                   @Param("to") int to,
                   @Param("auditBy") Long auditBy,
                   @Param("now") LocalDateTime now);
}
