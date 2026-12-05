package com.linkgather.settlement.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.settlement.entity.SettlementItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SettlementItemMapper extends BaseMapper<SettlementItem> {

    @Select("SELECT * FROM t_settlement_item WHERE bill_id = #{billId} ORDER BY id")
    List<SettlementItem> selectByBillId(@Param("billId") Long billId);
}
