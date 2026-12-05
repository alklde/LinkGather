package com.linkgather.trade.service;

import com.linkgather.marketing.service.ActivityService;
import com.linkgather.trade.dto.AdminOverviewVO;
import com.linkgather.trade.dto.OrderStatusCount;
import com.linkgather.trade.dto.OrderVO;
import com.linkgather.trade.dto.StatusCountVO;
import com.linkgather.trade.mapper.OrderMapper;
import com.linkgather.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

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

    private StatusCountVO toStatusCount(OrderStatusCount row) {
        return new StatusCountVO(row.getStatus(), OrderVO.statusText(row.getStatus()),
                row.getCnt() == null ? 0 : row.getCnt());
    }
}
