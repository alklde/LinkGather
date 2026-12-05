package com.linkgather.common.cache;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.linkgather.common.lock.LockTemplate;
import com.linkgather.common.util.JsonUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 三级缓存：Caffeine 本地缓存 → Redis → DB 回源。
 *
 * <p>关键设计：</p>
 * <ol>
 *   <li><b>逻辑过期</b>：Redis 里存 {"e": 过期时间戳, "v": 数据}，读取时判断 e 而不是依赖 Redis TTL。
 *       热点 key 过期时不会出现大量请求同时击穿 DB，读请求总能拿到旧值。</li>
 *   <li><b>互斥重建</b>：只有抢到分布式锁的线程回源，其余线程直接用旧值。</li>
 *   <li><b>空值缓存</b>：回源为空也写短 TTL，防止无效 id 反复打 DB。</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MultiLevelCache {

    private static final String NULL_PLACEHOLDER = "__NULL__";
    private static final Duration NULL_TTL = Duration.ofSeconds(60);

    private final StringRedisTemplate redisTemplate;
    private final LockTemplate lockTemplate;
    private final ObjectMapper mapper = JsonUtils.mapper();

    private final Cache<String, String> local = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(Duration.ofMinutes(1))
            .build();

    public <T> T get(String key, Class<T> type, Supplier<T> loader, Duration ttl) {
        Entry entry = readEntry(key);
        if (entry != null && !entry.expired()) {
            return convert(entry.value(), type);
        }
        Entry rebuilt = rebuild(key, loader, ttl);
        if (rebuilt == null) {
            return entry == null ? null : convert(entry.value(), type);
        }
        return convert(rebuilt.value(), type);
    }

    public <T> List<T> getList(String key, Class<T> elementType, Supplier<List<T>> loader, Duration ttl) {
        Entry entry = readEntry(key);
        if (entry != null && !entry.expired()) {
            return convertList(entry.value(), elementType);
        }
        Entry rebuilt = rebuild(key, loader, ttl);
        if (rebuilt == null) {
            return entry == null ? List.of() : convertList(entry.value(), elementType);
        }
        return convertList(rebuilt.value(), elementType);
    }

    public void evict(String key) {
        local.invalidate(key);
        redisTemplate.delete(key);
    }

    /**
     * 抢锁回源。抢不到锁返回 null，调用方降级用旧值。
     */
    private Entry rebuild(String key, Supplier<?> loader, Duration ttl) {
        Entry rebuilt = lockTemplate.tryExecute("lg:lock:cache:" + key, 0, 5_000, () -> {
            Entry current = readEntry(key);
            if (current != null && !current.expired()) {
                return current;
            }
            Object value = loader.get();
            write(key, value, ttl);
            return readEntry(key);
        });
        return rebuilt;
    }

    private void write(String key, Object value, Duration ttl) {
        ObjectNode node = mapper.createObjectNode();
        Duration effective = value == null ? NULL_TTL : ttl;
        node.put("e", System.currentTimeMillis() + effective.toMillis());
        if (value == null) {
            node.put("v", NULL_PLACEHOLDER);
        } else {
            node.set("v", mapper.valueToTree(value));
        }
        String json = node.toString();
        // Redis TTL 比逻辑过期多留 5 分钟，保证"逻辑过期后仍有旧值可读"
        redisTemplate.opsForValue().set(key, json, effective.plusSeconds(300));
        local.put(key, json);
    }

    private Entry readEntry(String key) {
        String raw = local.getIfPresent(key);
        if (raw == null) {
            raw = redisTemplate.opsForValue().get(key);
            if (raw != null) {
                local.put(key, raw);
            }
        }
        if (raw == null) {
            return null;
        }
        try {
            JsonNode node = mapper.readTree(raw);
            return new Entry(node.get("e").asLong(), node.get("v"));
        } catch (Exception e) {
            log.warn("缓存内容损坏，忽略 key={}", key, e);
            return null;
        }
    }

    private <T> T convert(JsonNode node, Class<T> type) {
        if (node == null || node.isNull() || NULL_PLACEHOLDER.equals(node.asText())) {
            return null;
        }
        return mapper.convertValue(node, type);
    }

    private <T> List<T> convertList(JsonNode node, Class<T> elementType) {
        if (node == null || node.isNull() || NULL_PLACEHOLDER.equals(node.asText())) {
            return List.of();
        }
        List<T> list = new ArrayList<>();
        for (JsonNode item : node) {
            list.add(mapper.convertValue(item, elementType));
        }
        return list;
    }

    private record Entry(long expireAt, JsonNode value) {
        boolean expired() {
            return System.currentTimeMillis() >= expireAt;
        }
    }
}
