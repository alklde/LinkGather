package com.linkgather.settlement.mapper;

import com.linkgather.settlement.entity.VerifiedOrderRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 结算读模型：订单归属团长需要 订单 → 活动 → 店铺 → 团长 三跳 JOIN。
 *
 * <p>这里直接写 JOIN 而不是调其他领域的 Service：结算只读、不改别人数据，
 * 用一条 SQL 拿全量数据比 N+1 循环更清楚，也避免结算高峰期拖慢交易库的写链路。</p>
 */
@Mapper
public interface SettlementQueryMapper {

    @Select("SELECT o.order_no, o.amount, o.verify_time FROM t_order o "
            + "JOIN t_group_activity a ON a.id = o.activity_id "
            + "JOIN t_shop s ON s.id = a.shop_id "
            + "WHERE s.leader_id = #{leaderId} AND o.status = 2 "
            + "AND o.verify_time >= #{from} AND o.verify_time < #{to}")
    List<VerifiedOrderRow> selectVerifiedOrders(@Param("leaderId") Long leaderId,
                                                @Param("from") LocalDateTime from,
                                                @Param("to") LocalDateTime to);
}
