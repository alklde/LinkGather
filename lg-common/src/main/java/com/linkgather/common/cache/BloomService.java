package com.linkgather.common.cache;

import com.google.common.hash.BloomFilter;
import com.google.common.hash.Funnels;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 布隆过滤器：挡掉"查不存在的 id"这类穿透请求，避免空值缓存被海量随机 id 撑爆。
 *
 * <p>取舍：内存版（每个实例各自预热），不做 Redis bitmap 多实例共享。
 * 原因：业务 id 量级小、允许误判不允许漏判，内存版零网络开销；
 * 若 id 规模到千万级需换 RedisBitmap 或布谷鸟过滤器。</p>
 */
@Slf4j
@Component
public class BloomService {

    private final Map<String, BloomFilter<CharSequence>> filters = new ConcurrentHashMap<>();
    private final List<BloomSource> sources;

    public BloomService(List<BloomSource> sources) {
        this.sources = sources;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        for (BloomSource source : sources) {
            BloomFilter<CharSequence> filter = BloomFilter.create(
                    Funnels.stringFunnel(StandardCharsets.UTF_8), Math.max(1000, source.keys().size() * 10L), 0.01);
            source.keys().forEach(filter::put);
            filters.put(source.name(), filter);
            log.info("布隆过滤器预热完成: name={}, size={}", source.name(), source.keys().size());
        }
    }

    public boolean mightContain(String name, Object key) {
        BloomFilter<CharSequence> filter = filters.get(name);
        return filter == null || filter.mightContain(String.valueOf(key));
    }

    public void put(String name, Object key) {
        BloomFilter<CharSequence> filter = filters.get(name);
        if (filter != null) {
            filter.put(String.valueOf(key));
        }
    }
}
