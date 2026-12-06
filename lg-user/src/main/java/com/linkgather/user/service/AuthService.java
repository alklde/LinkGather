package com.linkgather.user.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.auth.JwtTokenService;
import com.linkgather.common.auth.TokenClaims;
import com.linkgather.common.auth.TokenPair;
import com.linkgather.common.auth.TokenType;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.user.dto.LoginResponse;
import com.linkgather.user.dto.UserVO;
import com.linkgather.user.entity.User;
import com.linkgather.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

/**
 * 登录：手机号 + 验证码。
 * <p>选 JWT 后必须解决"登出/踢人"问题，这里用 jti 黑名单：登出时把 jti 写入 Redis，
 * TTL 设为令牌剩余有效期，过期自动清理，不会无限增长。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String BLACKLIST_KEY = "lg:auth:blacklist:";

    private final UserMapper userMapper;
    private final SmsCodeService smsCodeService;
    private final JwtTokenService jwtTokenService;
    private final SnowflakeIdGenerator idGenerator;
    private final StringRedisTemplate redisTemplate;

    @Transactional
    public LoginResponse login(String phone, String code) {
        smsCodeService.verify(phone, code);
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getPhone, phone));
        if (user == null) {
            user = register(phone);
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(ResultCode.FORBIDDEN);
        }
        TokenPair pair = jwtTokenService.issue(user.getId());
        return new LoginResponse(pair.accessToken(), pair.refreshToken(), pair.expiresIn(), UserVO.of(user));
    }

    /** 微信登录（演示环境 mock：code 换 openid，不调真实微信接口）。 */
    @Transactional
    public LoginResponse wechatLogin(String code) {
        if (code == null || code.isBlank()) {
            throw new BizException(ResultCode.PARAM_INVALID, "code 不能为空");
        }
        String openid = "mock-" + code.trim();
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getOpenid, openid));
        if (user == null) {
            user = new User();
            user.setId(idGenerator.nextId());
            user.setOpenid(openid);
            user.setPhone(mockWxPhone(openid));
            user.setNickname("微信用户" + openid.substring(openid.length() - 4));
            user.setStatus(1);
            userMapper.insert(user);
        }
        TokenPair pair = jwtTokenService.issue(user.getId());
        return new LoginResponse(pair.accessToken(), pair.refreshToken(), pair.expiresIn(), UserVO.of(user));
    }

    private String mockWxPhone(String openid) {
        int hash = Math.abs(openid.hashCode());
        return "wx" + String.format("%09d", hash % 1_000_000_000);
    }

    private User register(String phone) {
        User user = new User();
        user.setId(idGenerator.nextId());
        user.setPhone(phone);
        user.setNickname("邻居" + phone.substring(phone.length() - 4));
        user.setStatus(1);
        userMapper.insert(user);
        return user;
    }

    /** 刷新时旋转 refresh token：旧的立即拉黑，防止被窃取后重放。 */
    public LoginResponse refresh(String refreshToken) {
        TokenClaims claims = jwtTokenService.parse(refreshToken, TokenType.REFRESH);
        User user = userMapper.selectById(claims.userId());
        if (user == null) {
            throw new BizException(ResultCode.TOKEN_INVALID);
        }
        blacklist(claims);
        TokenPair pair = jwtTokenService.issue(user.getId());
        return new LoginResponse(pair.accessToken(), pair.refreshToken(), pair.expiresIn(), UserVO.of(user));
    }

    public void logout(String accessToken) {
        try {
            TokenClaims claims = jwtTokenService.parse(accessToken, TokenType.ACCESS);
            blacklist(claims);
        } catch (BizException e) {
            // token 已过期或非法，登出视为成功（幂等）
            log.debug("登出时 token 不可用，忽略: {}", e.getMessage());
        }
    }

    private void blacklist(TokenClaims claims) {
        long remaining = jwtTokenService.remainingSeconds(claims);
        if (remaining > 0) {
            redisTemplate.opsForValue().set(BLACKLIST_KEY + claims.jti(), "1", Duration.ofSeconds(remaining));
        }
    }
}
