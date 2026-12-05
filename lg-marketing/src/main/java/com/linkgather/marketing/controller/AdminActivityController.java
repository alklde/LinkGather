package com.linkgather.marketing.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.marketing.dto.ActivityVO;
import com.linkgather.marketing.service.ActivityService;
import com.linkgather.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台管理端：团购活动巡检与强制下架。
 */
@RestController
@RequestMapping("/api/admin/activities")
@RequiredArgsConstructor
public class AdminActivityController {

    private final ActivityService activityService;
    private final AdminService adminService;

    @GetMapping
    public Result<PageResult<ActivityVO>> page(@RequestParam(required = false) Integer status,
                                               @RequestParam(required = false) Long shopId,
                                               @RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "10") long size) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(activityService.adminPage(status, shopId, page, Math.min(size, 100)));
    }

    @PostMapping("/{id}/stop")
    public Result<Void> stop(@PathVariable Long id) {
        adminService.requireAdmin(UserContext.require());
        activityService.adminStop(id);
        return Result.ok();
    }
}
