package com.linkgather.shop.dto;

/**
 * @param distanceKm 与查询坐标的距离（公里），由 Redis GEO 计算
 */
public record NearbyShopVO(ShopVO shop, double distanceKm) {
}
