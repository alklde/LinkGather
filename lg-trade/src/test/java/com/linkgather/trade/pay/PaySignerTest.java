package com.linkgather.trade.pay;

import com.linkgather.trade.config.TradeProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaySignerTest {

    private PaySigner signer;

    @BeforeEach
    void setUp() {
        TradeProperties properties = new TradeProperties();
        properties.setPayCallbackSecret("unit-test-secret");
        signer = new PaySigner(properties);
    }

    @Test
    void 正确签名可以通过验签() {
        long now = System.currentTimeMillis() / 1000;
        String sign = signer.sign("O123", new BigDecimal("19.90"), now);
        assertTrue(signer.verify("O123", new BigDecimal("19.90"), now, sign));
        // 金额精度不同但数值相等（19.9 == 19.90），签名内容按 scale=2 归一化后一致
        assertTrue(signer.verify("O123", new BigDecimal("19.9"), now, sign));
    }

    @Test
    void 篡改金额或订单号会导致验签失败() {
        long now = System.currentTimeMillis() / 1000;
        String sign = signer.sign("O123", new BigDecimal("19.90"), now);
        assertFalse(signer.verify("O123", new BigDecimal("0.01"), now, sign));
        assertFalse(signer.verify("O999", new BigDecimal("19.90"), now, sign));
    }

    @Test
    void 超过时间窗口的回调被判为过期() {
        long stale = System.currentTimeMillis() / 1000 - 301;
        String sign = signer.sign("O123", new BigDecimal("19.90"), stale);
        assertFalse(signer.verify("O123", new BigDecimal("19.90"), stale, sign));
    }

    @Test
    void 空签名直接拒绝() {
        long now = System.currentTimeMillis() / 1000;
        assertFalse(signer.verify("O123", new BigDecimal("19.90"), now, null));
    }

    @Test
    void 换密钥后旧签名失效() {
        long now = System.currentTimeMillis() / 1000;
        String sign = signer.sign("O123", new BigDecimal("19.90"), now);
        TradeProperties another = new TradeProperties();
        another.setPayCallbackSecret("another-secret");
        assertNotEquals(sign, new PaySigner(another).sign("O123", new BigDecimal("19.90"), now));
        assertFalse(new PaySigner(another).verify("O123", new BigDecimal("19.90"), now, sign));
    }
}
