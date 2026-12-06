package com.linkgather.trade.service;

import com.linkgather.marketing.service.ActivityService;
import com.linkgather.trade.dto.AdminOverviewVO;
import com.linkgather.trade.dto.OrderStatusCount;
import com.linkgather.trade.dto.OrderVO;
import com.linkgather.trade.dto.SalesPointVO;
import com.linkgather.trade.dto.StatusCountVO;
import com.linkgather.trade.dto.TopProductVO;
import com.linkgather.trade.mapper.OrderMapper;
import com.linkgather.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端经营看板：一次请求聚合订单、用户、活动三类数据。
 *
 * <p>全部是只读聚合查询，数据量小可以直接 count/sum；真实大促场景应换成
 * 定时预聚合或数仓，避免管理端看板压到交易库。</p>
 */
@Service
@RequiredArgsConstructor
public class AdminStatsService {

    private final OrderMapper orderMapper;
    private final AdminService adminService;
    private final ActivityService activityService;

    public AdminOverviewVO overview() {
        List<StatusCountVO> statusCounts = orderMapper.countByStatus().stream()
                .map(this::toStatusCount)
                .toList();
        BigDecimal paidAmount = orderMapper.sumPaidAmount();
        Long totalOrders = orderMapper.selectCount(null);
        return new AdminOverviewVO(
                adminService.countUsers(),
                totalOrders == null ? 0 : totalOrders,
                orderMapper.countToday(),
                paidAmount == null ? BigDecimal.ZERO : paidAmount,
                activityService.countRunning(),
                statusCounts);
    }

    /** 最近 N 天（含今天）的已支付/已核销订单趋势，缺失日期补 0。 */
    public List<SalesPointVO> salesTrend(int days) {
        int range = Math.max(1, Math.min(days, 30));
        LocalDate start = LocalDate.now().minusDays(range - 1L);
        List<Map<String, Object>> rows = orderMapper.selectDailySales(start.atStartOfDay());
        Map<String, SalesPointVO> byDay = new HashMap<>();
        for (Map<String, Object> row : rows) {
            String day = String.valueOf(row.get("day"));
            long count = ((Number) row.get("cnt")).longValue();
            BigDecimal amount = new BigDecimal(String.valueOf(row.get("amount")));
            byDay.put(day, new SalesPointVO(day, count, amount));
        }
        List<SalesPointVO> result = new ArrayList<>(range);
        for (int i = 0; i < range; i++) {
            String day = start.plusDays(i).toString();
            result.add(byDay.getOrDefault(day, new SalesPointVO(day, 0, BigDecimal.ZERO)));
        }
        return result;
    }

    /** 销量 TopN：订单→活动→商品三跳，只统计已支付/已核销。 */
    public List<TopProductVO> topProducts(int limit) {
        int size = Math.max(1, Math.min(limit, 50));
        return orderMapper.selectTopProducts(size).stream()
                .map(row -> new TopProductVO(
                        ((Number) row.get("productId")).longValue(),
                        String.valueOf(row.get("name")),
                        ((Number) row.get("cnt")).longValue(),
                        new BigDecimal(String.valueOf(row.get("amount")))))
                .toList();
    }

    private StatusCountVO toStatusCount(OrderStatusCount row) {
        return new StatusCountVO(row.getStatus(), OrderVO.statusText(row.getStatus()),
                row.getCnt() == null ? 0 : row.getCnt());
    }
}
