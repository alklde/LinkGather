package com.linkgather.shop.dto;

import com.linkgather.shop.entity.Product;

import java.math.BigDecimal;
import java.util.List;

public record ProductVO(Long id, Long shopId, String name, String category, Long categoryId, String mainImage,
                        BigDecimal price, String description, Integer status, List<SkuVO> skus) {

    public static ProductVO of(Product product, List<SkuVO> skus) {
        return new ProductVO(product.getId(), product.getShopId(), product.getName(), product.getCategory(), product.getCategoryId(),
                product.getMainImage(), product.getPrice(), product.getDescription(), product.getStatus(), skus);
    }
}
