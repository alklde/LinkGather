package com.linkgather.trade.dto;

import java.math.BigDecimal;
import java.util.List;

public record CartVO(List<CartItemVO> items, BigDecimal totalAmount, int checkedCount) {
}
