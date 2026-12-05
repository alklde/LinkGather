package com.linkgather.common.auth;

/**
 * @param userId   用户 id
 * @param jti      令牌唯一 id，用于黑名单
 * @param type     令牌类型
 * @param expireAt 过期时间戳（毫秒）
 */
public record TokenClaims(Long userId, String jti, TokenType type, long expireAt) {
}
