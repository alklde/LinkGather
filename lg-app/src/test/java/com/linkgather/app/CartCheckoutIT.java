package com.linkgather.app;

import com.linkgather.inventory.service.StockService;
import com.linkgather.trade.dto.CartAddRequest;
import com.linkgather.trade.dto.CartVO;
import com.linkgather.trade.dto.CheckoutResultVO;
import com.linkgather.trade.dto.OrderCreatedVO;
import com.linkgather.trade.service.CartService;
import com.linkgather.trade.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 购物车结算：两个活动按活动拆成两张订单、共用 batchNo；
 * 之后 4 个线程并发批次支付，订单只能被支付一次、每个团只入团一次。
 */
class CartCheckoutIT extends AbstractIntegrationTest {

    private static final Long USER_ID = 1002L;
    private static final Long SKU_ID = 5001L;

    @Autowired
    private CartService cartService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private StockService stockService;

    @Test
    void checkoutSplitsByActivityAndBatchPayIsIdempotent() throws Exception {
        long activityA = createActivity("IT-购物车A-" + System.nanoTime(), 5, 3, new BigDecimal("9.90"));
        long activityB = createActivity("IT-购物车B-" + System.nanoTime(), 5, 3, new BigDecimal("19.90"));

        cartService.add(USER_ID, new CartAddRequest(activityA, 1));
        cartService.add(USER_ID, new CartAddRequest(activityB, 2));

        CartVO cart = cartService.list(USER_ID);
        assertEquals(2, cart.items().size());
        assertEquals(0, new BigDecimal("49.70").compareTo(cart.totalAmount()));

        CheckoutResultVO checkout = cartService.checkout(USER_ID);
        assertNotNull(checkout.batchNo());
        assertEquals(2, checkout.orders().size(), "每个活动应生成一张订单");
        assertEquals(0, new BigDecimal("49.70").compareTo(checkout.totalAmount()));
        for (OrderCreatedVO order : checkout.orders()) {
            awaitOrder(order.orderNo());
        }
        assertEquals(2, count("SELECT COUNT(*) FROM t_order WHERE batch_no = ? AND status = 0", checkout.batchNo()));
        assertEquals(0, count("SELECT COUNT(*) FROM t_cart_item WHERE user_id = ?", USER_ID));

        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            futures.add(pool.submit(() -> {
                go.await(10, TimeUnit.SECONDS);
                try {
                    paymentService.payBatch(USER_ID, checkout.batchNo());
                } catch (RuntimeException ignored) {
                    // 另一个线程已经付完，返回"没有待支付订单"属于预期
                }
                return null;
            }));
        }
        go.countDown();
        for (Future<?> future : futures) {
            future.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertEquals(2, count("SELECT COUNT(*) FROM t_order WHERE batch_no = ? AND status = 1", checkout.batchNo()),
                "批次内订单应都已支付");
        assertEquals(2, count("SELECT COUNT(*) FROM t_payment p JOIN t_order o ON o.order_no = p.order_no WHERE o.batch_no = ?",
                checkout.batchNo()), "每张订单只能有一条支付单");
        assertEquals(1, count("SELECT member_count FROM t_group_instance WHERE activity_id = ?", activityA));
        assertEquals(1, count("SELECT member_count FROM t_group_instance WHERE activity_id = ?", activityB));
        assertEquals(4, stockService.getStock(activityA, SKU_ID), "A 活动应只扣 1 件");
        assertEquals(3, stockService.getStock(activityB, SKU_ID), "B 活动应只扣 2 件");
        assertTrue(count("SELECT COUNT(*) FROM t_stock_log WHERE activity_id = ? AND type = 'DEDUCT'", activityA) >= 1);
    }
}
