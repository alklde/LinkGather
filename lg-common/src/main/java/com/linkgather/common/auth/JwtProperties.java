package com.linkgather.common.auth;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 与登录态配置。
 */
@Data
@ConfigurationProperties(prefix = "linkgather.jwt")
public class JwtProperties {

    /** HMAC-SHA256 密钥，长度必须 >= 32 字节 */
    private String secret = "linkgather-dev-secret-key-please-change-in-production";

    /** access token 有效期（分钟） */
    private long accessTtlMinutes = 30;

    /** refresh token 有效期（天） */
    private long refreshTtlDays = 7;

    private String issuer = "linkgather";
}
