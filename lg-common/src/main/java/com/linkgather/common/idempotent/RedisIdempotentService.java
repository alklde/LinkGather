package com.linkgather.common.idempotent;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 请求级幂等：SETNX 抢占 key，抢不到说明重复提交。
 * <p>适用于"防止用户连点"这类弱一致场景；涉及资金/库存的最终幂等必须落到数据库唯一键。</p>
 */
@Component
@RequiredArgsConstructor
public class RedisIdempotentService {

    private final StringRedisTemplate redisTemplate;

    public boolean tryAcquire(String bizKey, Duration ttl) {
        Boolean ok = redisTemplate.opsForValue().setIfAbsent("lg:idem:" + bizKey, "1", ttl);
        return Boolean.TRUE.equals(ok);
    }
}
