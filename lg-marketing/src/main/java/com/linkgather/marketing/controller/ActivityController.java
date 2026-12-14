package com.linkgather.marketing.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.auth.UserContext;
import com.linkgather.common.exception.BizException;
import com.linkgather.marketing.dto.ActivityDetailVO;
import com.linkgather.marketing.dto.ActivityVO;
import com.linkgather.marketing.dto.CreateActivityRequest;
import com.linkgather.marketing.service.ActivityService;
import com.linkgather.user.entity.Leader;
import com.linkgather.user.service.LeaderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/activities")
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityService activityService;
    private final LeaderService leaderService;

    @PostMapping
    public Result<ActivityDetailVO> create(@RequestBody @Valid CreateActivityRequest request) {
        Leader leader = leaderService.requireApproved(UserContext.require());
        return Result.ok(activityService.create(leader.getId(), request));
    }

    @GetMapping("/{id}")
    public Result<ActivityDetailVO> detail(@PathVariable Long id) {
        ActivityDetailVO detail = activityService.detail(id);
        if (detail == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        return Result.ok(detail);
    }

    @GetMapping
    public Result<PageResult<ActivityVO>> page(@RequestParam(required = false) Integer status,
                                               @RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "10") long size) {
        return Result.ok(activityService.page(status, page, Math.min(size, 50)));
    }

    @GetMapping("/mine")
    public Result<PageResult<ActivityVO>> mine(@RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "10") long size) {
        Leader leader = leaderService.requireApproved(UserContext.require());
        return Result.ok(activityService.pageByLeader(leader.getId(), page, Math.min(size, 50)));
    }

    @GetMapping("/hot")
    public Result<List<ActivityDetailVO>> hot(@RequestParam(defaultValue = "10") int limit) {
        return Result.ok(activityService.hot(Math.min(limit, 50)));
    }

    @PostMapping("/{id}/stop")
    public Result<Void> stop(@PathVariable Long id) {
        activityService.stop(id, UserContext.require());
        return Result.ok();
    }
}
