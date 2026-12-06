package com.linkgather.trade.review.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.trade.review.dto.ReviewVO;
import com.linkgather.trade.review.service.ReviewService;
import com.linkgather.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reviews")
@RequiredArgsConstructor
public class AdminReviewController {

    private final ReviewService reviewService;
    private final AdminService adminService;

    @GetMapping
    public Result<PageResult<ReviewVO>> page(@RequestParam(required = false) Integer status,
                                             @RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10") long size) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(reviewService.adminPage(status, page, size));
    }

    @PostMapping("/{id}/hide")
    public Result<Void> hide(@PathVariable Long id) {
        adminService.requireAdmin(UserContext.require());
        reviewService.setStatus(id, 0);
        return Result.ok();
    }

    @PostMapping("/{id}/show")
    public Result<Void> show(@PathVariable Long id) {
        adminService.requireAdmin(UserContext.require());
        reviewService.setStatus(id, 1);
        return Result.ok();
    }
}
