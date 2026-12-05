package com.linkgather.settlement.service;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.inventory.service.StockService;
import com.linkgather.marketing.dto.ActivityDetailVO;
import com.linkgather.marketing.dto.ActivityVO;
import com.linkgather.marketing.entity.GroupActivity;
import com.linkgather.marketing.service.ActivityService;
import com.linkgather.settlement.dto.ReconcileResultVO;
import com.linkgather.settlement.entity.ReconcileRecord;
import com.linkgather.settlement.mapper.ReconcileRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 库存对账。
 *
 * <p>Redis 里的库存是"真相"，t_stock_log 是"证据"。
 * 正常扣减两条链路各写一份；一旦 Redis 丢数据（宕机、误删、主从切换丢写），
 * 就以流水重建：dbStock = 活动总库存 + SUM(delta)，与 Redis 比对后修正 Redis。</p>
 *
 * <p>只记 diff != 0 的对账结果，避免每天 500 条"一切正常"把表撑爆。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReconcileService {

    private final ActivityService activityService;
    private final StockService stockService;
    private final ReconcileRecordMapper recordMapper;
    private final SnowflakeIdGenerator idGenerator;

    public ReconcileResultVO reconcileActivity(Long activityId) {
        ActivityDetailVO detail = activityService.detail(activityId);
        if (detail == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        ActivityVO activity = detail.activity();
        int[] result = stockService.reconcile(activity.id(), activity.skuId(), activity.totalStock());
        if (result[2] != 0) {
            ReconcileRecord record = new ReconcileRecord();
            record.setId(idGenerator.nextId());
            record.setActivityId(activityId);
            record.setRedisStock(result[0]);
            record.setDbStock(result[1]);
            record.setDiff(result[2]);
            recordMapper.insert(record);
            log.warn("对账发现差异并已修正 activityId={}, redis={}, db={}", activityId, result[0], result[1]);
        }
        return new ReconcileResultVO(activityId, result[0], result[1], result[2], result[2] != 0);
    }

    public List<ReconcileRecord> history(Long activityId, int limit) {
        return recordMapper.recentOfActivity(activityId, limit);
    }

    /** 每天 03:00 对全部进行中的活动跑一遍。 */
    @Scheduled(cron = "0 0 3 * * ?")
    public void reconcileRunningActivities() {
        PageResult<ActivityVO> running = activityService.page(GroupActivity.STATUS_RUNNING, 1, 500);
        int diffCount = 0;
        for (ActivityVO activity : running.records()) {
            try {
                if (reconcileActivity(activity.id()).diff() != 0) {
                    diffCount++;
                }
            } catch (RuntimeException e) {
                log.error("对账失败 activityId={}", activity.id(), e);
            }
        }
        log.info("每日库存对账完成，扫描 {} 个活动，差异 {} 个", running.records().size(), diffCount);
    }
}
