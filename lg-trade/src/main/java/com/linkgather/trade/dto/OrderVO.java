package com.linkgather.trade.dto;

import com.linkgather.trade.entity.Order;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderVO(String orderNo, String batchNo, Long activityId, Integer quantity, BigDecimal amount,
                      BigDecimal discountAmount, Long couponId,
                      Integer status, String statusText, LocalDateTime payTime, String verifyCode,
                      LocalDateTime verifyTime, LocalDateTime createTime) {

    public static OrderVO of(Order order) {
        boolean showVerifyCode = order.getStatus() != null
                && (order.getStatus() == Order.STATUS_PAID || order.getStatus() == Order.STATUS_VERIFIED);
        return new OrderVO(order.getOrderNo(), order.getBatchNo(), order.getActivityId(), order.getQuantity(), order.getAmount(),
                order.getDiscountAmount(), order.getCouponId(),
                order.getStatus(), statusText(order.getStatus()),
                order.getPayTime(), showVerifyCode ? order.getVerifyCode() : null,
                order.getVerifyTime(), order.getCreateTime());
    }

    public static String statusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case Order.STATUS_UNPAID -> "待支付";
            case Order.STATUS_PAID -> "已支付，待自提";
            case Order.STATUS_VERIFIED -> "已核销";
            case Order.STATUS_CANCELLED -> "已取消";
            case Order.STATUS_REFUNDED -> "已退款";
            default -> "未知";
        };
    }
}
