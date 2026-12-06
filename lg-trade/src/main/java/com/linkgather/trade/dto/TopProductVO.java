package com.linkgather.trade.dto;

import java.math.BigDecimal;

public record TopProductVO(Long productId, String name, long orderCount, BigDecimal amount) {
}
