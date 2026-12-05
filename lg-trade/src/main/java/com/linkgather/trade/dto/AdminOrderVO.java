package com.linkgather.trade.dto;

import com.linkgather.trade.entity.Order;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端订单视图：比 C 端多出 userId、groupId、关单时间等排查字段。
 */
public record AdminOrderVO(String orderNo, String batchNo, Long userId, Long activityId, Long groupInstanceId,
                           Long skuId, Integer quantity, BigDecimal amount, Integer status,
                           String statusText, LocalDateTime payTime, String verifyCode,
                           LocalDateTime verifyTime, LocalDateTime closeTime, LocalDateTime createTime) {

    public static AdminOrderVO of(Order order) {
        return new AdminOrderVO(order.getOrderNo(), order.getBatchNo(), order.getUserId(), order.getActivityId(),
                order.getGroupInstanceId(), order.getSkuId(), order.getQuantity(), order.getAmount(),
                order.getStatus(), OrderVO.statusText(order.getStatus()), order.getPayTime(),
                order.getVerifyCode(), order.getVerifyTime(), order.getCloseTime(), order.getCreateTime());
    }
}
