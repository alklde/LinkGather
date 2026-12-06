package com.linkgather.marketing.dto;

import com.linkgather.marketing.entity.Coupon;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CouponVO(Long id, Long shopId, String title, Integer type, BigDecimal threshold,
                       BigDecimal amount, BigDecimal discount, Integer stock, Integer total,
                       LocalDateTime beginTime, LocalDateTime endTime, Boolean claimed) {

    public static CouponVO of(Coupon c, boolean claimed) {
        return new CouponVO(c.getId(), c.getShopId(), c.getTitle(), c.getType(), c.getThreshold(),
                c.getAmount(), c.getDiscount(), c.getStock(), c.getTotal(), c.getBeginTime(), c.getEndTime(), claimed);
    }
}
