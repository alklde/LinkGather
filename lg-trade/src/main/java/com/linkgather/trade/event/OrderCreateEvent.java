package com.linkgather.trade.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 下单事件：先扣 Redis 库存、再异步落库。
 *
 * <p>为什么不直接同步写库：秒杀/开团瞬间的写请求集中在一个时间点，
 * 异步落库把"扣库存"和"插订单"解耦，Redis 挡住流量，MySQL 按自己的节奏消费。
 * 事件里带上总库存，落库失败补偿回滚库存时不需要再查活动表。</p>
 */
public record OrderCreateEvent(String orderNo, Long userId, Long activityId, Long skuId,
                               Integer quantity, BigDecimal amount, Integer targetMembers,
                               Integer totalStock, LocalDateTime deadline, String batchNo,
                               Long couponId, BigDecimal discountAmount) {
}
