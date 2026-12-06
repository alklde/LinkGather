package com.linkgather.trade.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.trade.dto.SalesPointVO;
import com.linkgather.trade.dto.TopProductVO;
import com.linkgather.trade.service.AdminStatsService;
import com.linkgather.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
public class AdminStatsController {

    private final AdminStatsService statsService;
    private final AdminService adminService;

    @GetMapping("/sales")
    public Result<List<SalesPointVO>> sales(@RequestParam(defaultValue = "7") int days) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(statsService.salesTrend(days));
    }

    @GetMapping("/top-products")
    public Result<List<TopProductVO>> topProducts(@RequestParam(defaultValue = "10") int limit) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(statsService.topProducts(limit));
    }
}
