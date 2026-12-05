package com.linkgather.fulfillment.dto;

import com.linkgather.trade.entity.Order;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record VerifyOrderVO(String orderNo, Long activityId, Integer quantity, BigDecimal amount,
                            LocalDateTime verifyTime, Long operatorId) {

    public static VerifyOrderVO of(Order order, Long operatorId) {
        return new VerifyOrderVO(order.getOrderNo(), order.getActivityId(), order.getQuantity(),
                order.getAmount(), order.getVerifyTime(), operatorId);
    }
}
