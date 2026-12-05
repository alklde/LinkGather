package com.linkgather.trade.dto;

import java.time.LocalDateTime;

/**
 * 下单是异步落库的（先扣库存 + 发事件），所以这里只返回订单号和支付截止时间，
 * 前端拿订单号轮询/直接发起支付即可。
 */
public record OrderCreatedVO(String orderNo, LocalDateTime payDeadline) {
}
