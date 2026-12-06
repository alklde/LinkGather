package com.linkgather.common.auth;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "linkgather.auth")
public class AuthProperties {

    /** 免登录路径（Ant 风格） */
    private List<String> permitPaths = new ArrayList<>(List.of(
            "/api/auth/**",
            "/api/pay/callback",
            "/api/products/**",
            "/api/activities/**",
            "/api/groups/**",
            "/api/shops/**",
            "/api/pickup-points/**",
            "/uploads/**",
            "/actuator/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html"
    ));
}
