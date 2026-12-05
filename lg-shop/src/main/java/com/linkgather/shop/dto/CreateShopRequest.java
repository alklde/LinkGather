package com.linkgather.shop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreateShopRequest(
        @NotBlank String name,
        @NotBlank String address,
        @NotNull BigDecimal longitude,
        @NotNull BigDecimal latitude,
        String logo) {
}
