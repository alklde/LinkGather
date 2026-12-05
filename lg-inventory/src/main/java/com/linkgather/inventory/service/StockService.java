package com.linkgather.inventory.service;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.inventory.entity.StockLog;
import com.linkgather.inventory.mapper.StockLogMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 活动库存。
 *
 * <p>为什么库存放 Redis 而不是直接 UPDATE stock = stock - 1：</p>
 * <ol>
 *   <li>瞬时并发下 DB 行锁是瓶颈，Redis 单线程 + Lua 天然串行；</li>
 *   <li>扣减和"是否够"的判断必须在同一次原子操作里，否则会超卖（check-then-act 竞态）。</li>
 * </ol>
 *
 * <p>可靠性：Redis 扣减成功后写一条 t_stock_log（唯一键幂等），
 * 定时任务用 SUM(delta) 与 Redis 对账，Redis 数据丢失也能从流水重建。</p>
 */
@Slf4j
@Service
public class StockService {

    private static final String STOCK_KEY_PREFIX = "lg:stock:activity:";
    private static final long NOT_INITIALIZED = -1L;
    private static final long NOT_ENOUGH = -2L;

    private final StringRedisTemplate redisTemplate;
    private final StockLogMapper stockLogMapper;
    private final DefaultRedisScript<Long> deductScript;
    private final DefaultRedisScript<Long> rollbackScript;

    public StockService(StringRedisTemplate redisTemplate, StockLogMapper stockLogMapper) {
        this.redisTemplate = redisTemplate;
        this.stockLogMapper = stockLogMapper;
        this.deductScript = loadScript("scripts/stock_deduct.lua");
        this.rollbackScript = loadScript("scripts/stock_rollback.lua");
    }

    private DefaultRedisScript<Long> loadScript(String path) {
        try {
            String script = StreamUtils.copyToString(new ClassPathResource(path).getInputStream(),
                    StandardCharsets.UTF_8);
            return new DefaultRedisScript<>(script, Long.class);
        } catch (IOException e) {
            throw new UncheckedIOException("加载 Lua 脚本失败: " + path, e);
        }
    }

    public String stockKey(Long activityId, Long skuId) {
        return STOCK_KEY_PREFIX + activityId + ":" + skuId;
    }

    /** 活动创建时把库存灌进 Redis（不设过期，活动结束由清理任务删除）。 */
    public void initStock(Long activityId, Long skuId, int totalStock) {
        redisTemplate.opsForValue().set(stockKey(activityId, skuId), String.valueOf(totalStock));
        log.info("库存初始化 activityId={}, skuId={}, stock={}", activityId, skuId, totalStock);
    }

    /**
     * 启动时兜底初始化：只为"缺失"的库存 key 赋值，不覆盖已有值。
     * 值用 totalStock + SUM(delta) 推算，而不是直接写 totalStock——
     * 否则 Redis 重启后会把已经扣掉的库存又"还原"成满库存，导致超卖。
     */
    public void ensureStock(Long activityId, Long skuId, int totalStock) {
        int expected = totalStock + stockLogMapper.sumDelta(activityId, skuId);
        Boolean created = redisTemplate.opsForValue()
                .setIfAbsent(stockKey(activityId, skuId), String.valueOf(expected));
        if (Boolean.TRUE.equals(created)) {
            log.info("库存缺失，按流水重建 activityId={}, skuId={}, stock={}", activityId, skuId, expected);
        }
    }

    /**
     * 扣减库存。返回扣减后的剩余库存。
     * 注意：调用方拿到成功即为"占位成功"，后续订单落库失败必须调用 {@link #rollback} 补偿。
     */
    public long deduct(Long activityId, Long skuId, String orderNo, int quantity) {
        Long remain = redisTemplate.execute(deductScript,
                List.of(stockKey(activityId, skuId)), String.valueOf(quantity));
        if (remain == null) {
            throw new BizException(ResultCode.STOCK_NOT_INITIALIZED);
        }
        if (remain == NOT_INITIALIZED) {
            throw new BizException(ResultCode.STOCK_NOT_INITIALIZED);
        }
        if (remain == NOT_ENOUGH) {
            throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
        }
        insertLog(activityId, skuId, orderNo, -quantity, StockLog.TYPE_DEDUCT);
        return remain;
    }

    /**
     * 回滚库存（订单超时取消 / 拼团解散退款）。
     * 幂等：先写 ROLLBACK 流水，唯一键冲突说明已回滚过，直接返回。
     */
    public void rollback(Long activityId, Long skuId, String orderNo, int quantity, int totalStock) {
        StockLog entry = new StockLog();
        entry.setActivityId(activityId);
        entry.setSkuId(skuId);
        entry.setOrderNo(orderNo);
        entry.setDelta(quantity);
        entry.setType(StockLog.TYPE_ROLLBACK);
        try {
            stockLogMapper.insert(entry);
        } catch (DuplicateKeyException e) {
            log.debug("库存已回滚过，忽略 orderNo={}", orderNo);
            return;
        }
        Long remain = redisTemplate.execute(rollbackScript, List.of(stockKey(activityId, skuId)),
                String.valueOf(quantity), String.valueOf(totalStock));
        if (remain != null && remain == NOT_INITIALIZED) {
            log.warn("回滚时库存 key 不存在，按总库存重建 activityId={}, skuId={}", activityId, skuId);
            initStock(activityId, skuId, totalStock);
        }
    }

    public int getStock(Long activityId, Long skuId) {
        String value = redisTemplate.opsForValue().get(stockKey(activityId, skuId));
        return value == null ? -1 : Integer.parseInt(value);
    }

    /**
     * 对账：以 DB 流水为准，Redis 仅作缓存。
     * 返回 [redisStock, dbStock, diff]。
     */
    public int[] reconcile(Long activityId, Long skuId, int totalStock) {
        int redisStock = getStock(activityId, skuId);
        int dbStock = totalStock + stockLogMapper.sumDelta(activityId, skuId);
        int diff = redisStock - dbStock;
        if (diff != 0) {
            log.warn("库存对账不一致 activityId={}, skuId={}, redis={}, db={}, diff={}",
                    activityId, skuId, redisStock, dbStock, diff);
            // 以 DB 为准修正 Redis
            redisTemplate.opsForValue().set(stockKey(activityId, skuId), String.valueOf(dbStock));
        }
        return new int[]{redisStock, dbStock, diff};
    }

    private void insertLog(Long activityId, Long skuId, String orderNo, int delta, String type) {
        StockLog entry = new StockLog();
        entry.setActivityId(activityId);
        entry.setSkuId(skuId);
        entry.setOrderNo(orderNo);
        entry.setDelta(delta);
        entry.setType(type);
        try {
            stockLogMapper.insert(entry);
        } catch (DuplicateKeyException e) {
            // 同订单同类型重复扣减：把本次多扣的还回去，并向上抛出重复请求
            log.warn("重复扣减，回滚本次操作 orderNo={}", orderNo);
            redisTemplate.execute(rollbackScript, List.of(stockKey(activityId, skuId)),
                    String.valueOf(-delta), String.valueOf(Integer.MAX_VALUE));
            throw new BizException(ResultCode.DUPLICATE_REQUEST);
        }
    }
}
