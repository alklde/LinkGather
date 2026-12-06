package com.linkgather.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.trade.dto.OrderStatusCount;
import com.linkgather.trade.entity.Order;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface OrderMapper extends BaseMapper<Order> {

    @Select("SELECT * FROM t_order WHERE order_no = #{orderNo}")
    Order selectByOrderNo(@Param("orderNo") String orderNo);

    /** 加锁读：重复回调时需要看到最新已提交数据（快照读会读到旧快照）。 */
    @Select("SELECT * FROM t_order WHERE order_no = #{orderNo} FOR UPDATE")
    Order selectByOrderNoForUpdate(@Param("orderNo") String orderNo);

    @Select("SELECT COUNT(*) FROM t_order WHERE order_no = #{orderNo}")
    int countByOrderNo(@Param("orderNo") String orderNo);

    /** 条件更新即状态机：只有待支付的订单能被置为已支付，天然幂等。 */
    @Update("UPDATE t_order SET status = 1, pay_time = #{payTime}, version = version + 1 "
            + "WHERE order_no = #{orderNo} AND status = 0")
    int markPaid(@Param("orderNo") String orderNo, @Param("payTime") LocalDateTime payTime);

    @Update("UPDATE t_order SET status = 3, close_time = #{now}, version = version + 1 "
            + "WHERE order_no = #{orderNo} AND status = 0")
    int markClosed(@Param("orderNo") String orderNo, @Param("now") LocalDateTime now);

    @Update("UPDATE t_order SET status = 4, version = version + 1 "
            + "WHERE order_no = #{orderNo} AND status IN (1, 3)")
    int markRefunded(@Param("orderNo") String orderNo);

    /** 用户申请退款通过：只允许已支付（未核销）的订单退款。 */
    @Update("UPDATE t_order SET status = 4, version = version + 1 "
            + "WHERE order_no = #{orderNo} AND status = 1")
    int markRefundedFromPaid(@Param("orderNo") String orderNo);

    @Update("UPDATE t_order SET group_instance_id = #{groupId} WHERE order_no = #{orderNo}")
    int bindGroup(@Param("orderNo") String orderNo, @Param("groupId") Long groupId);

    @Select("SELECT * FROM t_order WHERE group_instance_id = #{groupId} AND status = 1")
    List<Order> selectPaidByGroup(@Param("groupId") Long groupId);

    @Select("SELECT * FROM t_order WHERE verify_code = #{code} AND status = 1")
    Order selectPaidByVerifyCode(@Param("code") String code);

    @Update("UPDATE t_order SET status = 2, verify_time = #{now}, version = version + 1 "
            + "WHERE order_no = #{orderNo} AND status = 1")
    int markVerified(@Param("orderNo") String orderNo, @Param("now") LocalDateTime now);

    @Select("SELECT order_no FROM t_order WHERE status = 0 AND create_time < #{deadline} ORDER BY id LIMIT #{limit}")
    List<String> selectUnpaidBefore(@Param("deadline") LocalDateTime deadline, @Param("limit") int limit);

    @Select("SELECT * FROM t_order WHERE batch_no = #{batchNo} AND user_id = #{userId} AND status = 0 ORDER BY id")
    List<Order> selectUnpaidByBatch(@Param("batchNo") String batchNo, @Param("userId") Long userId);

    @Select("SELECT * FROM t_order WHERE user_id = #{userId} AND create_time >= #{from} AND create_time < #{to} AND status = 2")
    List<Order> selectVerifiedBetween(@Param("userId") Long userId,
                                      @Param("from") LocalDateTime from,
                                      @Param("to") LocalDateTime to);

    /** 成交金额：已支付与已核销都算成交（退款/取消不算）。 */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM t_order WHERE status IN (1, 2)")
    BigDecimal sumPaidAmount();

    @Select("SELECT COUNT(*) FROM t_order WHERE create_time >= CURDATE()")
    long countToday();

    @Select("SELECT status, COUNT(*) AS cnt FROM t_order GROUP BY status")
    List<OrderStatusCount> countByStatus();

    @Select("""
            SELECT DATE(create_time) AS day, COUNT(*) AS cnt, COALESCE(SUM(amount), 0) AS amount
            FROM t_order
            WHERE status IN (1, 2) AND create_time >= #{from}
            GROUP BY DATE(create_time)
            ORDER BY day
            """)
    List<Map<String, Object>> selectDailySales(@Param("from") LocalDateTime from);

    @Select("""
            SELECT a.product_id AS productId, p.name AS name, COUNT(*) AS cnt,
                   COALESCE(SUM(o.amount), 0) AS amount
            FROM t_order o
            JOIN t_group_activity a ON a.id = o.activity_id
            JOIN t_product p ON p.id = a.product_id
            WHERE o.status IN (1, 2)
            GROUP BY a.product_id, p.name
            ORDER BY cnt DESC
            LIMIT #{limit}
            """)
    List<Map<String, Object>> selectTopProducts(@Param("limit") int limit);
}
