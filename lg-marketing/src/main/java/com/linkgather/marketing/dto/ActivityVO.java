package com.linkgather.marketing.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.linkgather.marketing.entity.GroupActivity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 活动的"静态部分"：可缓存，不含实时库存与拼团进度。
 */
public record ActivityVO(@JsonSerialize(using = ToStringSerializer.class) Long id, Long shopId, Long productId, Long skuId, String title,
                         BigDecimal groupPrice, BigDecimal originPrice, Integer targetMembers,
                         Integer totalStock, LocalDateTime startTime, LocalDateTime endTime,
                         Integer status, Integer heat, String productName, String shopName) {

    public static ActivityVO of(GroupActivity activity, String productName, String shopName) {
        return new ActivityVO(activity.getId(), activity.getShopId(), activity.getProductId(),
                activity.getSkuId(), activity.getTitle(), activity.getGroupPrice(), activity.getOriginPrice(),
                activity.getTargetMembers(), activity.getTotalStock(), activity.getStartTime(),
                activity.getEndTime(), activity.getStatus(), activity.getHeat(), productName, shopName);
    }
}
