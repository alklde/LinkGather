package com.linkgather.user.dto;

/**
 * @param expiresIn access token 有效期（秒）
 */
public record LoginResponse(String accessToken, String refreshToken, long expiresIn, UserVO user) {
}
