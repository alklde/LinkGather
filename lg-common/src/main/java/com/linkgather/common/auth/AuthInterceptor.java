package com.linkgather.common.auth;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;

/**
 * 登录拦截器：
 * 1. 白名单直接放行；
 * 2. 解析 Bearer access token；
 * 3. 校验 Redis 黑名单（登出、改密后立即失效）；
 * 4. 写入 UserContext，请求结束后必须清理，否则线程池复用会造成越权。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    public static final String BLACKLIST_KEY_PREFIX = "lg:auth:blacklist:";

    /**
     * 这些路径的写操作也必须匿名可访问（登录、支付回调）。
     * 其余白名单路径只对读请求放行：/api/shops/** 下还有 POST 开店，
     * 如果整个路径前缀都放行，开店接口就拿不到 UserContext。
     */
    private static final List<String> ANY_METHOD_PUBLIC = List.of("/api/auth/**", "/api/pay/callback");

    private final JwtTokenService jwtTokenService;
    private final AuthProperties authProperties;
    private final StringRedisTemplate redisTemplate;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String uri = request.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        boolean whitelisted = authProperties.getPermitPaths().stream().anyMatch(p -> pathMatcher.match(p, uri));
        if (whitelisted) {
            boolean anyMethod = ANY_METHOD_PUBLIC.stream().anyMatch(p -> pathMatcher.match(p, uri));
            boolean safeMethod = "GET".equalsIgnoreCase(request.getMethod())
                    || "HEAD".equalsIgnoreCase(request.getMethod());
            if (anyMethod || safeMethod) {
                return true;
            }
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        TokenClaims claims = jwtTokenService.parse(header.substring(7), TokenType.ACCESS);
        Boolean blacklisted = redisTemplate.hasKey(BLACKLIST_KEY_PREFIX + claims.jti());
        if (Boolean.TRUE.equals(blacklisted)) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        UserContext.set(claims.userId());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
}
