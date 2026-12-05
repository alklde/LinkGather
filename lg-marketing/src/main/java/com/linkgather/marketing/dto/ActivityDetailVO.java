package com.linkgather.marketing.dto;

/**
 * 活动详情：静态信息走缓存，库存实时读 Redis，避免缓存与库存不一致。
 */
public record ActivityDetailVO(ActivityVO activity, int remainingStock, boolean joinable) {
}
