package com.linkgather.settlement.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.settlement.entity.SettlementBill;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface SettlementBillMapper extends BaseMapper<SettlementBill> {

    @Select("SELECT * FROM t_settlement_bill WHERE leader_id = #{leaderId} "
            + "AND period_start = #{periodStart} AND period_end = #{periodEnd}")
    SettlementBill selectByLeaderAndPeriod(@Param("leaderId") Long leaderId,
                                           @Param("periodStart") LocalDate periodStart,
                                           @Param("periodEnd") LocalDate periodEnd);

    @Select("SELECT * FROM t_settlement_bill WHERE leader_id = #{leaderId} ORDER BY period_start DESC")
    List<SettlementBill> selectByLeader(@Param("leaderId") Long leaderId);

    @Select("SELECT * FROM t_settlement_bill WHERE bill_no = #{billNo}")
    SettlementBill selectByBillNo(@Param("billNo") String billNo);
}
