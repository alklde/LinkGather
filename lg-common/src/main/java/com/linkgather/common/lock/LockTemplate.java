package com.linkgather.common.lock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 分布式锁模板。统一使用 Redisson：可重入、看门狗续期、释放时校验持有者。
 * <p>key 规范：lg:lock:{biz}:{id}</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LockTemplate {

    private final RedissonClient redissonClient;

    /**
     * 获取锁执行业务；拿不到锁直接抛 {@link LockBusyException}，由调用方决定降级策略。
     */
    public <T> T execute(String lockKey, long waitMillis, long leaseMillis, Supplier<T> action) {
        RLock lock = redissonClient.getLock(lockKey);
        boolean locked = false;
        try {
            locked = lock.tryLock(waitMillis, leaseMillis, TimeUnit.MILLISECONDS);
            if (!locked) {
                throw new LockBusyException(lockKey);
            }
            return action.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LockBusyException(lockKey);
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 拿不到锁返回 null，适合缓存重建这类"抢不到就降级"的场景。
     */
    public <T> T tryExecute(String lockKey, long waitMillis, long leaseMillis, Supplier<T> action) {
        RLock lock = redissonClient.getLock(lockKey);
        try {
            if (!lock.tryLock(waitMillis, leaseMillis, TimeUnit.MILLISECONDS)) {
                return null;
            }
            try {
                return action.get();
            } finally {
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    public static class LockBusyException extends RuntimeException {
        public LockBusyException(String key) {
            super("获取分布式锁失败: " + key);
        }
    }
}
