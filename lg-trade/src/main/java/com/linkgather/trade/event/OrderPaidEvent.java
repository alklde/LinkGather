package com.linkgather.trade.event;

import java.math.BigDecimal;

/** 支付成功领域事件：用于来单提醒等旁路通知，不参与主事务。 */
public record OrderPaidEvent(String orderNo, Long userId, Long activityId, BigDecimal amount) {
}
