package com.linkgather.trade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_payment")
public class Payment {

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_SUCCESS = 1;

    private Long id;
    private String payNo;
    private String orderNo;
    private BigDecimal amount;
    private String channel;
    private Integer status;
    private LocalDateTime callbackTime;
    private LocalDateTime createTime;
}
