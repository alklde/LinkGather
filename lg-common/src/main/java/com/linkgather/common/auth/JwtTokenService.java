package com.linkgather.common.auth;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 签发与解析。
 * <p>选择 JWT 而非 Redis 存 token 的原因：无状态、网关/多服务可独立校验；
 * 代价是登出需要黑名单，因此每个 token 带 jti，登出时把 jti 写入 Redis 并设置剩余 TTL。</p>
 */
@Component
public class JwtTokenService {

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtTokenService(JwtProperties properties) {
        this.properties = properties;
        byte[] bytes = properties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("linkgather.jwt.secret 至少需要 32 字节");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public TokenPair issue(Long userId) {
        long now = System.currentTimeMillis();
        String access = build(userId, TokenType.ACCESS, now, properties.getAccessTtlMinutes() * 60_000);
        String refresh = build(userId, TokenType.REFRESH, now, properties.getRefreshTtlDays() * 86_400_000);
        return new TokenPair(access, refresh, properties.getAccessTtlMinutes() * 60);
    }

    private String build(Long userId, TokenType type, long now, long ttlMillis) {
        return Jwts.builder()
                .issuer(properties.getIssuer())
                .subject(String.valueOf(userId))
                .id(UUID.randomUUID().toString())
                .claim("type", type.name())
                .issuedAt(new Date(now))
                .expiration(new Date(now + ttlMillis))
                .signWith(key)
                .compact();
    }

    public TokenClaims parse(String token, TokenType expected) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(properties.getIssuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            TokenType actual = TokenType.valueOf(claims.get("type", String.class));
            if (actual != expected) {
                throw new BizException(ResultCode.TOKEN_INVALID);
            }
            return new TokenClaims(
                    Long.valueOf(claims.getSubject()),
                    claims.getId(),
                    actual,
                    claims.getExpiration().getTime());
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ResultCode.TOKEN_INVALID);
        }
    }

    /** 令牌剩余有效秒数，用于黑名单 TTL；已过期返回 0。 */
    public long remainingSeconds(TokenClaims claims) {
        long left = claims.expireAt() - Instant.now().toEpochMilli();
        return Math.max(0, left / 1000);
    }
}
