package com.linkgather.trade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_order")
public class Order {

    public static final int STATUS_UNPAID = 0;
    public static final int STATUS_PAID = 1;
    public static final int STATUS_VERIFIED = 2;
    public static final int STATUS_CANCELLED = 3;
    public static final int STATUS_REFUNDED = 4;

    private Long id;
    private String orderNo;
    /** 购物车一次结算生成的多个订单共用一个批次号，便于批量支付。 */
    private String batchNo;
    private Long userId;
    private Long activityId;
    private Long groupInstanceId;
    private Long skuId;
    private Integer quantity;
    private BigDecimal amount;
    private Long couponId;
    private BigDecimal discountAmount;
    private Integer status;
    private LocalDateTime payTime;
    private String verifyCode;
    private LocalDateTime verifyTime;
    private LocalDateTime closeTime;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
