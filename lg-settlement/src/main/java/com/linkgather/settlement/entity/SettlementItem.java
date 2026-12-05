package com.linkgather.settlement.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_settlement_item")
public class SettlementItem {

    private Long id;
    private Long billId;
    private String orderNo;
    private BigDecimal amount;
    private BigDecimal commission;
    private LocalDateTime createTime;
}
