package com.linkgather.fulfillment.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.fulfillment.dto.VerifyRecordVO;
import com.linkgather.fulfillment.service.VerifyService;
import com.linkgather.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台管理端：核销记录查询（对账、纠纷排查用）。
 */
@RestController
@RequestMapping("/api/admin/verify-records")
@RequiredArgsConstructor
public class AdminVerifyController {

    private final VerifyService verifyService;
    private final AdminService adminService;

    @GetMapping
    public Result<PageResult<VerifyRecordVO>> page(@RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "10") long size) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(verifyService.pageRecords(page, Math.min(size, 100)));
    }
}
