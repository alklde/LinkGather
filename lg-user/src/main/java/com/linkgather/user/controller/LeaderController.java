package com.linkgather.user.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.user.dto.LeaderApplyRequest;
import com.linkgather.user.dto.LeaderVO;
import com.linkgather.user.service.LeaderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/leaders")
@RequiredArgsConstructor
public class LeaderController {

    private final LeaderService leaderService;

    @PostMapping("/apply")
    public Result<LeaderVO> apply(@RequestBody @Valid LeaderApplyRequest request) {
        return Result.ok(leaderService.apply(UserContext.require(), request));
    }

    @GetMapping("/me")
    public Result<LeaderVO> me() {
        return Result.ok(leaderService.me(UserContext.require()));
    }
}
