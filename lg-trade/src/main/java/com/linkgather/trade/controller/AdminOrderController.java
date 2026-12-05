package com.linkgather.trade.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.trade.dto.AdminOrderVO;
import com.linkgather.trade.dto.AdminOverviewVO;
import com.linkgather.trade.service.AdminStatsService;
import com.linkgather.trade.service.OrderService;
import com.linkgather.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * 平台管理端：订单查询、详情、CSV 导出与经营看板。
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminOrderController {

    private final OrderService orderService;
    private final AdminStatsService statsService;
    private final AdminService adminService;

    @GetMapping("/orders")
    public Result<PageResult<AdminOrderVO>> page(@RequestParam(required = false) Integer status,
                                                 @RequestParam(required = false) String orderNo,
                                                 @RequestParam(required = false) Long userId,
                                                 @RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "10") long size) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(orderService.adminPage(status, orderNo, userId, page, Math.min(size, 100)));
    }

    /** 导出与列表同一套过滤条件；路径是字面量，优先于 /{orderNo} 匹配。 */
    @GetMapping(value = "/orders/export.csv", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Integer status,
                                         @RequestParam(required = false) String orderNo,
                                         @RequestParam(required = false) Long userId) {
        adminService.requireAdmin(UserContext.require());
        String csv = orderService.exportCsv(status, orderNo, userId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=orders.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/orders/{orderNo}")
    public Result<AdminOrderVO> detail(@PathVariable String orderNo) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(orderService.adminDetail(orderNo));
    }

    @GetMapping("/stats/overview")
    public Result<AdminOverviewVO> overview() {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(statsService.overview());
    }
}
