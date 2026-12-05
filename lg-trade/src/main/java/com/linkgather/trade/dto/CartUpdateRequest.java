package com.linkgather.trade.dto;

/**
 * 修改购物车：quantity 与 checked 都可缺省，传哪个改哪个。
 */
public record CartUpdateRequest(Integer quantity, Integer checked) {
}
