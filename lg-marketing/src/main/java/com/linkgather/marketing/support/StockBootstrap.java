package com.linkgather.marketing.support;

import com.linkgather.inventory.service.StockService;
import com.linkgather.marketing.entity.GroupActivity;
import com.linkgather.marketing.mapper.GroupActivityMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 启动时把进行中活动的库存补进 Redis。
 *
 * <p>线上更常见的是"活动创建时就初始化"，这个类补的是两类缺口：
 * SQL 导入的演示/历史数据、以及 Redis 故障丢失 key 的情况。
 * ensureStock 只做 setIfAbsent，不会覆盖运行中的库存值。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockBootstrap {

    private final GroupActivityMapper activityMapper;
    private final StockService stockService;

    @EventListener(ApplicationReadyEvent.class)
    public void bootstrap() {
        List<GroupActivity> running = activityMapper.selectList(null).stream()
                .filter(a -> a.getStatus() == GroupActivity.STATUS_RUNNING)
                .toList();
        running.forEach(activity ->
                stockService.ensureStock(activity.getId(), activity.getSkuId(), activity.getTotalStock()));
        log.info("启动库存检查完成，进行中活动 {} 个", running.size());
    }
}
