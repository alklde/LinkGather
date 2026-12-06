package com.linkgather.trade.dto;

import java.math.BigDecimal;

public record SalesPointVO(String date, long orderCount, BigDecimal amount) {
}
