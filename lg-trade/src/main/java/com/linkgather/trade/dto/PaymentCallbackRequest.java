package com.linkgather.trade.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * 支付网关回调。sign = HMAC-SHA256(orderNo|amount|timestamp, secret)，防止伪造回调。
 */
public record PaymentCallbackRequest(
        @NotBlank String payNo,
        @NotBlank String orderNo,
        @NotNull BigDecimal amount,
        @NotNull Long timestamp,
        @NotBlank String sign) {
}
