package com.linkgather.common.auth;

/**
 * 双令牌：短期 access + 长期 refresh，refresh 可轮换。
 *
 * @param accessToken     访问令牌
 * @param refreshToken    刷新令牌
 * @param expiresIn       访问令牌剩余有效秒数
 */
public record TokenPair(String accessToken, String refreshToken, long expiresIn) {
}
