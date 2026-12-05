package com.linkgather.marketing.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CreateActivityRequest(
        @NotNull Long shopId,
        @NotNull Long productId,
        @NotNull Long skuId,
        @NotBlank String title,
        @NotNull @DecimalMin("0.01") BigDecimal groupPrice,
        @NotNull @DecimalMin("0.01") BigDecimal originPrice,
        @NotNull @Min(2) Integer targetMembers,
        @NotNull @Min(1) Integer totalStock,
        @NotNull LocalDateTime startTime,
        @NotNull @Future LocalDateTime endTime) {
}
