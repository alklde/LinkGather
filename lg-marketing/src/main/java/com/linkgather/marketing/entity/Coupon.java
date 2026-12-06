package com.linkgather.marketing.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_coupon")
public class Coupon {
    public static final int TYPE_CASH = 1;
    public static final int TYPE_DISCOUNT = 2;

    private Long id;
    private Long shopId;
    private String title;
    private Integer type;
    private BigDecimal threshold;
    private BigDecimal amount;
    private BigDecimal discount;
    private Integer stock;
    private Integer total;
    private LocalDateTime beginTime;
    private LocalDateTime endTime;
    private Integer status;
    private LocalDateTime createTime;
}
