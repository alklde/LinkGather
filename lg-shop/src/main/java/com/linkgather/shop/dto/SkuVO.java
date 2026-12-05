package com.linkgather.shop.dto;

import com.linkgather.shop.entity.Sku;

import java.math.BigDecimal;

public record SkuVO(Long id, String name, BigDecimal price) {

    public static SkuVO of(Sku sku) {
        return new SkuVO(sku.getId(), sku.getName(), sku.getPrice());
    }
}
