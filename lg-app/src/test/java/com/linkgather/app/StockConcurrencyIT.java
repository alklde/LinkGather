package com.linkgather.app;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.inventory.service.StockService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 库存并发扣减：60 个线程抢 20 件库存。
 *
 * <p>验证三件事：成功数恰好等于库存、库存不会被扣成负数、
 * 流水条数与成功扣减数一致（说明 Lua 扣减与流水写入没有错位）。</p>
 */
class StockConcurrencyIT extends AbstractIntegrationTest {

    private static final Long SKU_ID = 5001L;

    @Autowired
    private StockService stockService;

    @Test
    void concurrentDeductDoesNotOversell() throws Exception {
        long activityId = createActivity("IT-库存并发-" + System.nanoTime(), 20, 5);
        int attempts = 60;

        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch ready = new CountDownLatch(attempts);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger soldOut = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < attempts; i++) {
            final int index = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await(10, TimeUnit.SECONDS);
                try {
                    stockService.deduct(activityId, SKU_ID, "IT-STOCK-" + activityId + "-" + index, 1);
                    success.incrementAndGet();
                } catch (BizException e) {
                    assertEquals(ResultCode.STOCK_NOT_ENOUGH.getCode(), e.getCode());
                    soldOut.incrementAndGet();
                }
                return null;
            }));
        }

        assertTrue(ready.await(10, TimeUnit.SECONDS), "线程未能全部就绪");
        go.countDown();
        for (Future<?> future : futures) {
            future.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertEquals(20, success.get(), "成功扣减数应恰好等于库存");
        assertEquals(40, soldOut.get(), "其余请求应因库存不足被拒绝");
        assertEquals(0, stockService.getStock(activityId, SKU_ID), "库存应扣到 0");
        assertEquals(20, count("SELECT COUNT(*) FROM t_stock_log WHERE activity_id = ? AND type = 'DEDUCT'", activityId),
                "流水条数应与成功扣减数一致");
    }
}
