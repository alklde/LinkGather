package com.linkgather.user.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.user.dto.LoginRequest;
import com.linkgather.user.dto.LoginResponse;
import com.linkgather.user.dto.RefreshRequest;
import com.linkgather.user.dto.WechatLoginRequest;
import com.linkgather.user.service.AuthService;
import com.linkgather.user.service.SmsCodeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SmsCodeService smsCodeService;

    @PostMapping("/sms-code")
    public Result<Map<String, Object>> sendCode(
            @RequestParam @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确") String phone) {
        String code = smsCodeService.send(phone);
        return Result.ok(code == null ? Map.of("expireSeconds", 300) : Map.of("expireSeconds", 300, "devCode", code));
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@RequestBody @Valid LoginRequest request) {
        return Result.ok(authService.login(request.phone(), request.code()));
    }

    @PostMapping("/wechat")
    public Result<LoginResponse> wechat(@RequestBody @Valid WechatLoginRequest request) {
        return Result.ok(authService.wechatLogin(request.code()));
    }

    @PostMapping("/refresh")
    public Result<LoginResponse> refresh(@RequestBody @Valid RefreshRequest request) {
        return Result.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        if (!StringUtils.hasText(authorization) || !authorization.startsWith("Bearer ")) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        authService.logout(authorization.substring(7));
        return Result.ok();
    }
}
