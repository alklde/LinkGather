package com.linkgather.common.ratelimit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 基于 Redis 的固定窗口限流。
 * <p>为什么用 Lua：INCR 与 EXPIRE 必须原子执行，否则进程在两条命令之间挂掉会产生永不过期的计数 key。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimiterService {

    private static final DefaultRedisScript<Long> SCRIPT = new DefaultRedisScript<>("""
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[2])
            end
            if current > tonumber(ARGV[1]) then
                return 0
            end
            return 1
            """, Long.class);

    private final StringRedisTemplate redisTemplate;

    public boolean tryAcquire(String key, int limit, long windowMillis) {
        Long result = redisTemplate.execute(SCRIPT, List.of(key), String.valueOf(limit), String.valueOf(windowMillis));
        return result != null && result == 1L;
    }
}
