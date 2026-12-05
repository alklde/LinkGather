package com.linkgather.settlement.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("t_settlement_bill")
public class SettlementBill {

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_SETTLED = 1;

    private Long id;
    private String billNo;
    private Long leaderId;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private Integer orderCount;
    private BigDecimal totalAmount;
    private BigDecimal commissionRate;
    private BigDecimal commission;
    private Integer status;
    private LocalDateTime createTime;
}
