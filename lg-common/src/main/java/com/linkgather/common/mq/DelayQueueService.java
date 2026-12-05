package com.linkgather.common.mq;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBlockingQueue;
import org.redisson.api.RDelayedQueue;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 延迟队列（Redisson 实现）：订单超时关闭、拼团到期解散都走这里。
 *
 * <p>与 RocketMQ 延迟消息等价，但不需要额外部署中间件；
 * 缺点是精度依赖轮询、消息存 Redis（可接受，Redis 本身是持久化 + AOF）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DelayQueueService {

    private final RedissonClient redissonClient;
    private final Map<String, RBlockingQueue<String>> blockingQueues = new ConcurrentHashMap<>();
    private final Map<String, RDelayedQueue<String>> delayedQueues = new ConcurrentHashMap<>();

    public void offer(String queue, String payload, long delay, TimeUnit unit) {
        delayed(queue).offer(payload, delay, unit);
        log.debug("延迟任务入队 queue={}, payload={}, delay={}{}", queue, payload, delay, unit);
    }

    /** 取出到期任务，没有则返回 null（非阻塞）。 */
    public String poll(String queue) {
        return blocking(queue).poll();
    }

    /** 单次最多取 n 条，避免单个调度周期被大量到期任务卡住。 */
    public java.util.List<String> pollBatch(String queue, int max) {
        java.util.List<String> result = new java.util.ArrayList<>(max);
        for (int i = 0; i < max; i++) {
            String item = blocking(queue).poll();
            if (item == null) {
                break;
            }
            result.add(item);
        }
        return result;
    }

    private RBlockingQueue<String> blocking(String queue) {
        return blockingQueues.computeIfAbsent(queue, redissonClient::getBlockingQueue);
    }

    private RDelayedQueue<String> delayed(String queue) {
        return delayedQueues.computeIfAbsent(queue, q -> redissonClient.getDelayedQueue(blocking(q)));
    }
}
