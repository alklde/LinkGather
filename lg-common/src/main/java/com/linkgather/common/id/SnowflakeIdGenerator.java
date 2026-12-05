package com.linkgather.common.id;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 雪花算法：41 位时间戳 + 5 位数据中心 + 5 位机器 + 12 位序列。
 * <p>订单号、账单号统一由它生成，避免自增主键暴露业务量，也方便分库分表后全局唯一。</p>
 */
@Component
public class SnowflakeIdGenerator {

    private static final long EPOCH = 1735689600000L; // 2025-01-01
    private static final long WORKER_BITS = 5L;
    private static final long DATACENTER_BITS = 5L;
    private static final long SEQUENCE_BITS = 12L;
    private static final long MAX_SEQUENCE = ~(-1L << SEQUENCE_BITS);
    private static final long WORKER_SHIFT = SEQUENCE_BITS;
    private static final long DATACENTER_SHIFT = SEQUENCE_BITS + WORKER_BITS;
    private static final long TIMESTAMP_SHIFT = SEQUENCE_BITS + WORKER_BITS + DATACENTER_BITS;

    private final long workerId;
    private final long datacenterId;
    private long lastTimestamp = -1L;
    private long sequence = 0L;

    public SnowflakeIdGenerator(@Value("${linkgather.snowflake.worker-id:1}") long workerId,
                                @Value("${linkgather.snowflake.datacenter-id:1}") long datacenterId) {
        if (workerId < 0 || workerId > 31 || datacenterId < 0 || datacenterId > 31) {
            throw new IllegalArgumentException("workerId/datacenterId 必须位于 [0,31]");
        }
        this.workerId = workerId;
        this.datacenterId = datacenterId;
    }

    public synchronized long nextId() {
        long now = System.currentTimeMillis();
        if (now < lastTimestamp) {
            // 时钟回拨：小回拨等待，大回拨直接失败，避免生成重复 id
            long offset = lastTimestamp - now;
            if (offset > 5) {
                throw new IllegalStateException("系统时钟回拨 " + offset + "ms，拒绝生成 id");
            }
            while (now <= lastTimestamp) {
                now = System.currentTimeMillis();
            }
        }
        if (now == lastTimestamp) {
            sequence = (sequence + 1) & MAX_SEQUENCE;
            if (sequence == 0) {
                while ((now = System.currentTimeMillis()) <= lastTimestamp) {
                    // 当前毫秒序列用尽，自旋到下一毫秒
                }
            }
        } else {
            sequence = 0L;
        }
        lastTimestamp = now;
        return ((now - EPOCH) << TIMESTAMP_SHIFT)
                | (datacenterId << DATACENTER_SHIFT)
                | (workerId << WORKER_SHIFT)
                | sequence;
    }

    public String nextIdStr() {
        return String.valueOf(nextId());
    }
}
