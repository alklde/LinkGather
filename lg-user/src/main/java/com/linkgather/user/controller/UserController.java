package com.linkgather.user.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.user.dto.UpdateProfileRequest;
import com.linkgather.user.dto.UserVO;
import com.linkgather.user.service.UserService;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(userService.me(UserContext.require()));
    }

    @PutMapping("/me")
    public Result<UserVO> update(@RequestBody @Valid UpdateProfileRequest request) {
        return Result.ok(userService.updateProfile(UserContext.require(), request));
    }
}
