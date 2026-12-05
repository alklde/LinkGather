package com.linkgather.trade.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "linkgather.trade")
public class TradeProperties {

    /** 待支付订单超时时间（分钟） */
    private int payTimeoutMinutes = 30;

    /** 下单限流：窗口内允许的次数 */
    private int orderRateLimit = 5;

    /** 下单限流窗口（秒） */
    private int orderRateWindowSeconds = 10;

    /** 支付回调签名密钥 */
    private String payCallbackSecret = "linkgather-demo-secret-change-me";
}
