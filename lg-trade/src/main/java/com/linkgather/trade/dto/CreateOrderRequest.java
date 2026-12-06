package com.linkgather.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateOrderRequest(@NotNull Long activityId,
                                 @NotNull @Min(1) @Max(20) Integer quantity,
                                 Long couponId) {
}
