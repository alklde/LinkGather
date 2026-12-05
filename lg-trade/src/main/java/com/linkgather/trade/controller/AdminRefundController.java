package com.linkgather.trade.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.trade.dto.RefundVO;
import com.linkgather.trade.service.RefundService;
import com.linkgather.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 管理端退款审核。 */
@RestController
@RequestMapping("/api/admin/refunds")
@RequiredArgsConstructor
public class AdminRefundController {

    private final RefundService refundService;
    private final AdminService adminService;

    @GetMapping
    public Result<PageResult<RefundVO>> page(@RequestParam(required = false) Integer status,
                                             @RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10") long size) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(refundService.adminPage(status, page, size));
    }

    @PostMapping("/{refundNo}/approve")
    public Result<RefundVO> approve(@PathVariable String refundNo) {
        Long adminId = UserContext.require();
        adminService.requireAdmin(adminId);
        return Result.ok(refundService.approve(adminId, refundNo));
    }

    @PostMapping("/{refundNo}/reject")
    public Result<RefundVO> reject(@PathVariable String refundNo) {
        Long adminId = UserContext.require();
        adminService.requireAdmin(adminId);
        return Result.ok(refundService.reject(adminId, refundNo));
    }
}
