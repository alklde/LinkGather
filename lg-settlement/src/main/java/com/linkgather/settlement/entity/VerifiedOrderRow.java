package com.linkgather.settlement.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 结算查询的读模型（JOIN t_order / t_group_activity / t_shop 的结果）。 */
@Data
public class VerifiedOrderRow {

    private String orderNo;
    private BigDecimal amount;
    private LocalDateTime verifyTime;
}
