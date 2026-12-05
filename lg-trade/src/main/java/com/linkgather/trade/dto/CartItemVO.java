package com.linkgather.trade.dto;

import java.math.BigDecimal;

/**
 * 购物车展示项：价格、标题来自活动，库存实时读 Redis。
 */
public record CartItemVO(Long id, Long activityId, String title, Long skuId, BigDecimal price,
                         Integer quantity, BigDecimal amount, boolean checked,
                         int remainingStock, boolean joinable) {
}
