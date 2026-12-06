package com.linkgather.marketing.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CouponRequest(Long shopId,
                            @NotBlank @Size(max = 100) String title,
                            @NotNull Integer type,
                            @NotNull @DecimalMin("0") BigDecimal threshold,
                            @DecimalMin("0") BigDecimal amount,
                            BigDecimal discount,
                            @NotNull @Min(1) Integer total,
                            @NotNull LocalDateTime beginTime,
                            @NotNull LocalDateTime endTime) {
}
