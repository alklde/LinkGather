package com.linkgather.trade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_refund")
public class Refund {

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_REFUNDED = 1;
    public static final int STATUS_REJECTED = 2;

    private Long id;
    private String refundNo;
    private String orderNo;
    private Long userId;
    private BigDecimal amount;
    private String reason;
    private Integer status;
    private Long auditBy;
    private LocalDateTime auditTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
