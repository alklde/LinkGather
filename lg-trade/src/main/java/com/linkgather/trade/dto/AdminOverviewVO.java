package com.linkgather.trade.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 管理端经营看板。
 *
 * @param totalUsers       注册用户数
 * @param totalOrders      订单总数
 * @param todayOrders      今日新增订单
 * @param paidAmount       成交金额（已支付 + 已核销）
 * @param runningActivities 进行中的活动数
 * @param statusCounts     订单状态分布
 */
public record AdminOverviewVO(long totalUsers, long totalOrders, long todayOrders,
                              BigDecimal paidAmount, long runningActivities,
                              List<StatusCountVO> statusCounts) {
}
