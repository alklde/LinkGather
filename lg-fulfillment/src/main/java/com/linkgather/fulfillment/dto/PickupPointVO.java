package com.linkgather.fulfillment.dto;

import com.linkgather.fulfillment.entity.PickupPoint;

import java.math.BigDecimal;

public record PickupPointVO(Long id, Long shopId, String name, String address,
                            BigDecimal longitude, BigDecimal latitude) {

    public static PickupPointVO of(PickupPoint point) {
        return new PickupPointVO(point.getId(), point.getShopId(), point.getName(),
                point.getAddress(), point.getLongitude(), point.getLatitude());
    }
}
