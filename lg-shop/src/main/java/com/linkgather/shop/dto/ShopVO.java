package com.linkgather.shop.dto;

import com.linkgather.shop.entity.Shop;

import java.math.BigDecimal;

public record ShopVO(Long id, Long leaderId, String name, String logo, String address,
                     BigDecimal longitude, BigDecimal latitude, Integer status, Integer businessStatus) {

    public static ShopVO of(Shop shop) {
        return new ShopVO(shop.getId(), shop.getLeaderId(), shop.getName(), shop.getLogo(),
                shop.getAddress(), shop.getLongitude(), shop.getLatitude(), shop.getStatus(), shop.getBusinessStatus());
    }
}
