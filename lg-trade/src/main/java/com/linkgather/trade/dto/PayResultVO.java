package com.linkgather.trade.dto;

import java.math.BigDecimal;

public record PayResultVO(String payNo, String orderNo, BigDecimal amount, boolean paid, Integer groupStatus) {
}
