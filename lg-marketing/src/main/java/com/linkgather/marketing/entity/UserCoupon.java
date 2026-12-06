package com.linkgather.marketing.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_user_coupon")
public class UserCoupon {
    public static final int STATUS_UNUSED = 0;
    public static final int STATUS_USED = 1;
    public static final int STATUS_EXPIRED = 2;

    private Long id;
    private Long userId;
    private Long couponId;
    private Integer status;
    private String orderNo;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
}
