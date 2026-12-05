package com.linkgather.trade.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 购物车结算结果：按活动拆成多个订单，共用同一个批次号，可一次批量支付。
 */
public record CheckoutResultVO(String batchNo, BigDecimal totalAmount, List<OrderCreatedVO> orders) {
}
