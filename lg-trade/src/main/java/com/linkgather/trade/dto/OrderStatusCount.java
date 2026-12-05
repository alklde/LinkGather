package com.linkgather.trade.dto;

import lombok.Data;

/**
 * 订单状态分布的行映射（MyBatis 按列名 status / cnt 填充）。
 */
@Data
public class OrderStatusCount {

    private Integer status;
    private Long cnt;
}
