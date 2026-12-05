package com.linkgather.user.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.user.dto.LeaderVO;
import com.linkgather.user.service.AdminService;
import com.linkgather.user.service.LeaderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * 平台管理端：团长申请审批。
 */
@RestController
@RequestMapping("/api/admin/leaders")
@RequiredArgsConstructor
public class AdminLeaderController {

    private final LeaderService leaderService;
    private final AdminService adminService;

    /** 按状态分页：0 待审核、1 已通过、2 已驳回。 */
    @GetMapping
    public Result<PageResult<LeaderVO>> page(@RequestParam(required = false) Integer status,
                                             @RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10") long size) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(leaderService.adminPage(status, page, Math.min(size, 100)));
    }

    /** 审批通过，可顺手调整分佣比例（不传则保留申请时的默认 5%）。 */
    @PostMapping("/{id}/approve")
    public Result<LeaderVO> approve(@PathVariable Long id,
                                    @RequestParam(required = false) BigDecimal commissionRate) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(leaderService.approve(id, commissionRate));
    }

    @PostMapping("/{id}/reject")
    public Result<LeaderVO> reject(@PathVariable Long id) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(leaderService.reject(id));
    }
}
