package com.linkgather.app;

import com.linkgather.inventory.service.StockService;
import com.linkgather.trade.dto.OrderCreatedVO;
import com.linkgather.trade.dto.PayResultVO;
import com.linkgather.trade.dto.PaymentCallbackRequest;
import com.linkgather.trade.entity.Order;
import com.linkgather.trade.pay.PaySigner;
import com.linkgather.trade.service.OrderService;
import com.linkgather.trade.service.PaymentCallbackService;
import com.linkgather.trade.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 支付回调幂等：同一笔支付被重复/并发通知 5 次。
 *
 * <p>期望：所有调用都返回 paid=true，但支付单、幂等记录、拼团成员数都只增加一次，
 * 库存也只扣一次——也就是"回调可以乱序、可以重复，但业务结果只能生效一次"。</p>
 */
class PaymentIdempotencyIT extends AbstractIntegrationTest {

    private static final Long USER_ID = 1002L;
    private static final Long SKU_ID = 5001L;

    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private PaymentCallbackService callbackService;
    @Autowired
    private PaySigner paySigner;
    @Autowired
    private StockService stockService;

    @Test
    void duplicateCallbacksAreIdempotent() throws Exception {
        long activityId = createActivity("IT-支付幂等-" + System.nanoTime(), 5, 3);
        OrderCreatedVO created = orderService.submit(USER_ID, activityId, 2, null);
        Order order = awaitOrder(created.orderNo());

        PayResultVO first = paymentService.pay(USER_ID, order.getOrderNo());
        assertTrue(first.paid());

        long timestamp = System.currentTimeMillis() / 1000;
        PaymentCallbackRequest callback = new PaymentCallbackRequest(first.payNo(), order.getOrderNo(),
                order.getAmount(), timestamp, paySigner.sign(order.getOrderNo(), order.getAmount(), timestamp));

        ExecutorService pool = Executors.newFixedThreadPool(5);
        List<Future<PayResultVO>> futures = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            futures.add(pool.submit(() -> callbackService.handle(callback)));
        }
        for (Future<PayResultVO> future : futures) {
            assertTrue(future.get(30, TimeUnit.SECONDS).paid(), "重复回调也应返回已支付结果");
        }
        pool.shutdown();

        assertEquals(1, count("SELECT COUNT(*) FROM t_payment WHERE order_no = ?", order.getOrderNo()));
        assertEquals(1, count("SELECT COUNT(*) FROM t_idempotent_record WHERE biz_key = ?", "pay:" + first.payNo()));
        assertEquals(Order.STATUS_PAID, orderMapper.selectByOrderNo(order.getOrderNo()).getStatus());
        assertEquals(1, count("SELECT member_count FROM t_group_instance WHERE activity_id = ?", activityId),
                "重复回调不能重复入团");
        assertEquals(3, stockService.getStock(activityId, SKU_ID), "库存只应扣一次");
    }
}
