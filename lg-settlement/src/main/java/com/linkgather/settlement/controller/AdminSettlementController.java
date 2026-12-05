package com.linkgather.settlement.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.settlement.dto.AdminBillVO;
import com.linkgather.settlement.service.SettlementService;
import com.linkgather.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台管理端：团长账单巡检与打款确认。
 */
@RestController
@RequestMapping("/api/admin/settlement/bills")
@RequiredArgsConstructor
public class AdminSettlementController {

    private final SettlementService settlementService;
    private final AdminService adminService;

    @GetMapping
    public Result<PageResult<AdminBillVO>> page(@RequestParam(required = false) Integer status,
                                                @RequestParam(defaultValue = "1") long page,
                                                @RequestParam(defaultValue = "10") long size) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(settlementService.adminPage(status, page, Math.min(size, 100)));
    }

    @PostMapping("/{billNo}/settle")
    public Result<AdminBillVO> settle(@PathVariable String billNo) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(settlementService.adminSettle(billNo));
    }
}
