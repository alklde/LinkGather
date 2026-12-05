package com.linkgather.trade.pay;

import com.linkgather.trade.config.TradeProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * 支付回调签名（HMAC-SHA256）。
 *
 * <p>真实项目里这是微信/支付宝的密钥在对面手里，我们只负责验签；
 * 这个 demo 用同一个类同时"签名"和"验签"，把支付网关的角色本地化，
 * 但验签、防篡改、金额校验的代码路径和线上是一致的。</p>
 *
 * <p>签名字段：orderNo|amount|timestamp。带 timestamp 是为了防重放，
 * 真实系统还应校验 timestamp 与服务器时间差（这里用单位秒，容忍 5 分钟）。</p>
 */
@Component
@RequiredArgsConstructor
public class PaySigner {

    private static final String ALGORITHM = "HmacSHA256";
    private static final long MAX_SKEW_SECONDS = 300;

    private final TradeProperties properties;

    public String sign(String orderNo, BigDecimal amount, long timestamp) {
        String content = orderNo + "|" + amount.setScale(2, RoundingMode.HALF_UP).toPlainString()
                + "|" + timestamp;
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(properties.getPayCallbackSecret().getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("支付签名计算失败", e);
        }
    }

    public boolean verify(String orderNo, BigDecimal amount, long timestamp, String sign) {
        if (sign == null || Math.abs(System.currentTimeMillis() / 1000 - timestamp) > MAX_SKEW_SECONDS) {
            return false;
        }
        return MessageDigest.isEqual(sign.getBytes(StandardCharsets.UTF_8),
                sign(orderNo, amount, timestamp).getBytes(StandardCharsets.UTF_8));
    }
}
