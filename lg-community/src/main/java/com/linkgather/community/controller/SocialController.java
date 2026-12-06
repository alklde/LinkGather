package com.linkgather.community.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.community.dto.ActionVO;
import com.linkgather.community.dto.UserProfileVO;
import com.linkgather.community.service.SocialService;
import com.linkgather.user.dto.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class SocialController {

    private final SocialService socialService;

    @GetMapping("/{id}/profile")
    public Result<UserProfileVO> profile(@PathVariable Long id) {
        return Result.ok(socialService.profile(UserContext.require(), id));
    }

    @PostMapping("/{id}/follow")
    public Result<ActionVO> follow(@PathVariable Long id) {
        return Result.ok(socialService.follow(UserContext.require(), id));
    }

    @GetMapping("/{id}/followers")
    public Result<List<UserVO>> followers(@PathVariable Long id) {
        return Result.ok(socialService.followers(id));
    }

    @GetMapping("/{id}/following")
    public Result<List<UserVO>> following(@PathVariable Long id) {
        return Result.ok(socialService.following(id));
    }
}
