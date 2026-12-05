package com.linkgather.common.mq;

import com.linkgather.common.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.connection.stream.StreamRecords;
import io.lettuce.core.RedisBusyException;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 基于 Redis Stream 的事件总线（至少一次投递 + 死信）。
 *
 * <p>为什么不用 pub/sub：pub/sub 不持久化，消费者宕机消息直接丢失；
 * Stream 有消费组和 PEL（pending entries list），未 ack 的消息会留在 pending 里，
 * 消费者重启后能从 "0" 重新读出来，满足下单这类"不能丢"的场景。</p>
 *
 * <p>投递语义为 at-least-once，因此消费端必须幂等（订单号唯一键 / 状态机 CAS）。</p>
 */
@Slf4j
@Component
public class RedisStreamEventBus implements EventPublisher {

    public static final String DLQ_SUFFIX = ".dlq";
    private static final String FIELD_PAYLOAD = "payload";
    private static final String FIELD_ATTEMPTS = "attempts";

    private final StringRedisTemplate redisTemplate;
    private final EventBusProperties properties;
    /** 延迟解析：处理器依赖服务，服务又依赖 EventPublisher，构造期注入会形成循环依赖。 */
    private final ObjectProvider<EventHandler> handlerProvider;
    private volatile Map<String, List<EventHandler>> handlersByTopic;
    /** 已确认创建过的消费组，避免每个轮询周期都发一条 XGROUP */
    private final Set<String> ensuredGroups = ConcurrentHashMap.newKeySet();

    public RedisStreamEventBus(StringRedisTemplate redisTemplate, EventBusProperties properties,
                               ObjectProvider<EventHandler> handlerProvider) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.handlerProvider = handlerProvider;
    }

    private Map<String, List<EventHandler>> handlers() {
        Map<String, List<EventHandler>> local = handlersByTopic;
        if (local == null) {
            synchronized (this) {
                local = handlersByTopic;
                if (local == null) {
                    local = handlerProvider.orderedStream().collect(Collectors.groupingBy(EventHandler::topic));
                    handlersByTopic = local;
                }
            }
        }
        return local;
    }

    @Override
    public void publish(String topic, Object payload) {
        Map<String, String> body = Map.of(
                FIELD_PAYLOAD, JsonUtils.toJson(payload),
                FIELD_ATTEMPTS, "0");
        RecordId id = redisTemplate.opsForStream().add(StreamRecords.newRecord().in(topic).ofMap(body));
        log.debug("事件已发布 topic={}, id={}", topic, id);
    }

    @Scheduled(fixedDelayString = "${linkgather.event.poll-interval-ms:200}")
    public void poll() {
        if (!properties.isEnabled()) {
            return;
        }
        handlers().forEach((topic, handlers) ->
                handlers.forEach(handler -> pollOne(topic, handler)));
    }

    private void pollOne(String topic, EventHandler handler) {
        String group = handler.group();
        ensureGroup(topic, group);
        Consumer consumer = Consumer.from(group, properties.getConsumerName());

        // 先处理上个周期没 ack 的消息（进程崩溃恢复），再读新消息
        List<MapRecord<String, Object, Object>> pending = read(consumer, topic, ReadOffset.from("0"));
        for (MapRecord<String, Object, Object> record : pending) {
            handleRecord(topic, group, handler, record);
        }
        if (!pending.isEmpty()) {
            return;
        }
        List<MapRecord<String, Object, Object>> fresh = read(consumer, topic, ReadOffset.lastConsumed());
        for (MapRecord<String, Object, Object> record : fresh) {
            handleRecord(topic, group, handler, record);
        }
    }

    @SuppressWarnings("unchecked")
    private List<MapRecord<String, Object, Object>> read(Consumer consumer, String topic, ReadOffset offset) {
        StreamReadOptions options = StreamReadOptions.empty().count(properties.getBatchSize());
        List<MapRecord<String, Object, Object>> records =
                redisTemplate.opsForStream().read(consumer, options, StreamOffset.create(topic, offset));
        return records == null ? List.of() : records;
    }

    private void handleRecord(String topic, String group, EventHandler handler,
                              MapRecord<String, Object, Object> record) {
        Map<Object, Object> value = record.getValue();
        String payload = String.valueOf(value.get(FIELD_PAYLOAD));
        int attempts = parseAttempts(value.get(FIELD_ATTEMPTS));
        try {
            handler.handle(payload);
            redisTemplate.opsForStream().acknowledge(topic, group, record.getId());
        } catch (Exception e) {
            log.error("事件消费失败 topic={}, id={}, attempts={}", topic, record.getId(), attempts, e);
            int next = attempts + 1;
            if (next >= properties.getMaxAttempts()) {
                redisTemplate.opsForStream().add(StreamRecords.newRecord()
                        .in(topic + DLQ_SUFFIX)
                        .ofMap(Map.of(FIELD_PAYLOAD, payload, FIELD_ATTEMPTS, String.valueOf(next))));
                log.error("事件进入死信队列 topic={}, id={}", topic, record.getId());
            } else {
                redisTemplate.opsForStream().add(StreamRecords.newRecord()
                        .in(topic)
                        .ofMap(Map.of(FIELD_PAYLOAD, payload, FIELD_ATTEMPTS, String.valueOf(next))));
            }
            redisTemplate.opsForStream().acknowledge(topic, group, record.getId());
        }
    }

    private int parseAttempts(Object raw) {
        try {
            return raw == null ? 0 : Integer.parseInt(String.valueOf(raw));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * 创建消费组，带 MKSTREAM：stream 不存在时一并创建，
     * 否则 XREADGROUP 会报 NOGROUP，首个事件还没产生时轮询会一直失败。
     */
    private void ensureGroup(String topic, String group) {
        if (!ensuredGroups.add(topic + "|" + group)) {
            return;
        }
        try {
            redisTemplate.execute((RedisConnection connection) -> connection.execute("XGROUP",
                    "CREATE".getBytes(StandardCharsets.UTF_8),
                    topic.getBytes(StandardCharsets.UTF_8),
                    group.getBytes(StandardCharsets.UTF_8),
                    "0-0".getBytes(StandardCharsets.UTF_8),
                    "MKSTREAM".getBytes(StandardCharsets.UTF_8)));
        } catch (RuntimeException e) {
            // BUSYGROUP 表示已存在，属于正常情况。
            // 注意：Spring Data Redis 会包一层 RedisSystemException("Error in execution")，
            // 真正的原因在 cause 链里，只看 getMessage() 会漏判，导致轮询任务每秒失败一次。
            if (!isAlreadyExists(e)) {
                ensuredGroups.remove(topic + "|" + group);
                throw e;
            }
        }
    }

    private boolean isAlreadyExists(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof RedisBusyException) {
                return true;
            }
            String message = t.getMessage();
            if (message != null && message.contains("BUSYGROUP")) {
                return true;
            }
        }
        return false;
    }
}
