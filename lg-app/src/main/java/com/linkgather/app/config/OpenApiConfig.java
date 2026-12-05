package com.linkgather.app.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    @Bean
    public OpenAPI linkGatherOpenApi() {
        return new OpenAPI().info(new Info()
                .title("邻集 LinkGather API")
                .version("1.0.0")
                .description("社区团购 + 到店自提：登录 → 逛活动 → 下单 → 模拟支付 → 成团 → 核销 → 结算"));
    }
}
