package com.linkgather.trade.job;

import com.linkgather.common.mq.DelayQueueService;
import com.linkgather.trade.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 订单超时关闭。
 *
 * <p>两条路径：</p>
 * <ol>
 *   <li>Redisson 延迟队列：下单时注册"30 分钟后关闭"，精度取决于轮询间隔；</li>
 *   <li>DB 兜底扫描：队列消息丢失/消费者长时间宕机时，按 create_time 扫超时订单。</li>
 * </ol>
 * <p>关闭动作本身用 "UPDATE ... WHERE status = 0" 抢占，两条路径重复执行也安全。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderCloseJob {

    private static final int BATCH_SIZE = 50;

    private final DelayQueueService delayQueueService;
    private final OrderService orderService;

    @Scheduled(fixedDelay = 1000, initialDelay = 5000)
    public void pollDelayQueue() {
        List<String> due = delayQueueService.pollBatch(OrderService.QUEUE_ORDER_CLOSE, BATCH_SIZE);
        for (String orderNo : due) {
            try {
                orderService.closeIfUnpaid(orderNo);
            } catch (RuntimeException e) {
                log.error("延迟队列关单失败，等待兜底扫描 orderNo={}", orderNo, e);
            }
        }
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void sweepExpiredOrders() {
        orderService.closeExpiredUnpaid();
    }
}
