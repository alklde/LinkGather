package com.linkgather.marketing.dto;

import com.linkgather.marketing.entity.Coupon;
import com.linkgather.marketing.entity.UserCoupon;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record UserCouponVO(Long id, Long couponId, String title, Integer type, BigDecimal threshold,
                           BigDecimal amount, BigDecimal discount, Long shopId, Integer status,
                           String statusText, String orderNo, LocalDateTime expireTime) {

    public static UserCouponVO of(UserCoupon uc, Coupon c) {
        String text = switch (uc.getStatus()) {
            case UserCoupon.STATUS_USED -> "已使用";
            case UserCoupon.STATUS_EXPIRED -> "已过期";
            default -> "未使用";
        };
        return new UserCouponVO(uc.getId(), uc.getCouponId(), c.getTitle(), c.getType(), c.getThreshold(),
                c.getAmount(), c.getDiscount(), c.getShopId(), uc.getStatus(), text, uc.getOrderNo(),
                uc.getExpireTime());
    }
}
