package com.linkgather.marketing.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.cache.MultiLevelCache;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.inventory.service.StockService;
import com.linkgather.marketing.dto.ActivityDetailVO;
import com.linkgather.marketing.dto.ActivityVO;
import com.linkgather.marketing.dto.CreateActivityRequest;
import com.linkgather.marketing.entity.GroupActivity;
import com.linkgather.marketing.mapper.GroupActivityMapper;
import com.linkgather.shop.dto.ProductVO;
import com.linkgather.shop.dto.ShopVO;
import com.linkgather.shop.entity.Shop;
import com.linkgather.shop.service.ProductService;
import com.linkgather.shop.service.ShopService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 团购活动。
 *
 * <p>缓存策略：活动详情（标题/价格/时间等静态信息）走多级缓存；
 * 剩余库存实时读 Redis，不进入缓存，避免"缓存库存"这种典型的脏数据源。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityService {

    private static final String CACHE_PREFIX = "lg:cache:activity:";
    private static final String HOT_KEY = "lg:activity:hot";
    private static final Duration CACHE_TTL = Duration.ofMinutes(2);

    private final GroupActivityMapper activityMapper;
    private final ProductService productService;
    private final ShopService shopService;
    private final StockService stockService;
    private final MultiLevelCache cache;
    private final StringRedisTemplate redisTemplate;
    private final SnowflakeIdGenerator idGenerator;

    @Transactional
    public ActivityDetailVO create(Long leaderId, CreateActivityRequest request) {
        Shop shop = shopService.requireShop(request.shopId());
        if (!shop.getLeaderId().equals(leaderId)) {
            throw new BizException(ResultCode.FORBIDDEN, "只能给自己的店铺开团");
        }
        ProductVO product = productService.detail(request.productId());
        if (product == null || !product.shopId().equals(shop.getId())) {
            throw new BizException(ResultCode.PRODUCT_NOT_FOUND, "商品不属于该店铺");
        }
        boolean skuMatched = product.skus().stream().anyMatch(sku -> sku.id().equals(request.skuId()));
        if (!skuMatched) {
            throw new BizException(ResultCode.PRODUCT_NOT_FOUND, "SKU 不属于该商品");
        }
        if (!request.endTime().isAfter(request.startTime())) {
            throw new BizException(ResultCode.PARAM_INVALID, "结束时间必须晚于开始时间");
        }
        if (request.groupPrice().compareTo(request.originPrice()) >= 0) {
            throw new BizException(ResultCode.PARAM_INVALID, "拼团价必须低于原价");
        }

        GroupActivity activity = new GroupActivity();
        activity.setId(idGenerator.nextId());
        activity.setShopId(request.shopId());
        activity.setProductId(request.productId());
        activity.setSkuId(request.skuId());
        activity.setTitle(request.title());
        activity.setGroupPrice(request.groupPrice());
        activity.setOriginPrice(request.originPrice());
        activity.setTargetMembers(request.targetMembers());
        activity.setTotalStock(request.totalStock());
        activity.setStartTime(request.startTime());
        activity.setEndTime(request.endTime());
        activity.setStatus(request.startTime().isAfter(LocalDateTime.now())
                ? GroupActivity.STATUS_NOT_STARTED : GroupActivity.STATUS_RUNNING);
        activity.setHeat(0);
        activityMapper.insert(activity);

        stockService.initStock(activity.getId(), activity.getSkuId(), activity.getTotalStock());
        return detail(activity.getId());
    }

    public ActivityDetailVO detail(Long id) {
        ActivityVO base = cache.get(CACHE_PREFIX + id, ActivityVO.class, () -> load(id), CACHE_TTL);
        if (base == null) {
            return null;
        }
        int remaining = stockService.getStock(id, base.skuId());
        ActivityVO current = withEffectiveStatus(base);
        return new ActivityDetailVO(current, remaining, isJoinable(current, remaining));
    }

    private ActivityVO load(Long id) {
        GroupActivity activity = activityMapper.selectById(id);
        if (activity == null) {
            return null;
        }
        ProductVO product = productService.detail(activity.getProductId());
        ShopVO shop = shopService.detail(activity.getShopId());
        return ActivityVO.of(activity,
                product == null ? null : product.name(),
                shop == null ? null : shop.name());
    }

    /** 状态以时间为准，避免定时任务延迟导致"已过期还能下单"。 */
    private ActivityVO withEffectiveStatus(ActivityVO vo) {
        LocalDateTime now = LocalDateTime.now();
        int status = vo.status();
        if (status == GroupActivity.STATUS_STOPPED) {
            return vo;
        }
        if (now.isBefore(vo.startTime())) {
            status = GroupActivity.STATUS_NOT_STARTED;
        } else if (now.isAfter(vo.endTime())) {
            status = GroupActivity.STATUS_ENDED;
        } else {
            status = GroupActivity.STATUS_RUNNING;
        }
        return new ActivityVO(vo.id(), vo.shopId(), vo.productId(), vo.skuId(), vo.title(),
                vo.groupPrice(), vo.originPrice(), vo.targetMembers(), vo.totalStock(),
                vo.startTime(), vo.endTime(), status, vo.heat(), vo.productName(), vo.shopName());
    }

    private boolean isJoinable(ActivityVO vo, int remaining) {
        return vo.status() == GroupActivity.STATUS_RUNNING && remaining > 0;
    }

    /** 下单前校验，由交易模块调用。 */
    public ActivityVO requireJoinable(Long id) {
        ActivityDetailVO detail = detail(id);
        if (detail == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        ActivityVO vo = detail.activity();
        if (vo.status() == GroupActivity.STATUS_NOT_STARTED) {
            throw new BizException(ResultCode.ACTIVITY_NOT_STARTED);
        }
        if (vo.status() == GroupActivity.STATUS_ENDED) {
            throw new BizException(ResultCode.ACTIVITY_ENDED);
        }
        if (vo.status() == GroupActivity.STATUS_STOPPED) {
            throw new BizException(ResultCode.ACTIVITY_CLOSED);
        }
        return vo;
    }

    public PageResult<ActivityVO> page(Integer status, long pageNo, long pageSize) {
        Page<GroupActivity> page = activityMapper.selectPage(Page.of(pageNo, pageSize),
                Wrappers.<GroupActivity>lambdaQuery()
                        .eq(status != null, GroupActivity::getStatus, status)
                        .orderByDesc(GroupActivity::getId));
        List<ActivityVO> records = new ArrayList<>(page.getRecords().size());
        for (GroupActivity activity : page.getRecords()) {
            ActivityVO vo = load(activity.getId());
            if (vo != null) {
                records.add(withEffectiveStatus(vo));
            }
        }
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }

    /** 团长工作台：只查自己店铺下的活动。 */
    public PageResult<ActivityVO> pageByLeader(Long leaderId, long pageNo, long pageSize) {
        Page<GroupActivity> page = activityMapper.selectPage(Page.of(pageNo, pageSize),
                Wrappers.<GroupActivity>lambdaQuery()
                        .inSql(GroupActivity::getShopId, "SELECT id FROM t_shop WHERE leader_id = " + leaderId)
                        .orderByDesc(GroupActivity::getId));
        List<ActivityVO> records = new ArrayList<>(page.getRecords().size());
        for (GroupActivity activity : page.getRecords()) {
            ActivityVO vo = load(activity.getId());
            if (vo != null) {
                records.add(withEffectiveStatus(vo));
            }
        }
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }

    /** 热门榜：ZSet 记录成团热度，读取时只取前 N 个 id 再走缓存。 */
    public List<ActivityDetailVO> hot(int limit) {
        Set<String> ids = redisTemplate.opsForZSet().reverseRange(HOT_KEY, 0, limit - 1L);
        List<ActivityDetailVO> result = new ArrayList<>();
        if (ids == null) {
            return result;
        }
        for (String id : ids) {
            ActivityDetailVO detail = detail(Long.valueOf(id));
            if (detail != null) {
                result.add(detail);
            }
        }
        return result;
    }

    public void incrHeat(Long activityId) {
        redisTemplate.opsForZSet().incrementScore(HOT_KEY, String.valueOf(activityId), 1);
        activityMapper.update(null, Wrappers.<GroupActivity>lambdaUpdate()
                .setSql("heat = heat + 1")
                .eq(GroupActivity::getId, activityId));
    }

    public void stop(Long activityId, Long leaderId) {
        GroupActivity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        Shop shop = shopService.requireShop(activity.getShopId());
        if (!shop.getLeaderId().equals(leaderId)) {
            throw new BizException(ResultCode.FORBIDDEN);
        }
        activityMapper.stopActivity(activityId);
        cache.evict(CACHE_PREFIX + activityId);
    }

    /** 管理端：跨店铺分页查看活动（可按状态、店铺过滤）。 */
    public PageResult<ActivityVO> adminPage(Integer status, Long shopId, long pageNo, long pageSize) {
        Page<GroupActivity> page = activityMapper.selectPage(Page.of(pageNo, pageSize),
                Wrappers.<GroupActivity>lambdaQuery()
                        .eq(status != null, GroupActivity::getStatus, status)
                        .eq(shopId != null, GroupActivity::getShopId, shopId)
                        .orderByDesc(GroupActivity::getId));
        List<ActivityVO> records = new ArrayList<>(page.getRecords().size());
        for (GroupActivity activity : page.getRecords()) {
            ActivityVO vo = load(activity.getId());
            if (vo != null) {
                records.add(withEffectiveStatus(vo));
            }
        }
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }

    /** 管理端：强制下架，不校验店铺归属。 */
    public void adminStop(Long activityId) {
        GroupActivity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        activityMapper.stopActivity(activityId);
        cache.evict(CACHE_PREFIX + activityId);
        log.info("管理端下架活动 activityId={}", activityId);
    }

    /** 看板用：当前进行中的活动数（以时间窗口为准）。 */
    public long countRunning() {
        LocalDateTime now = LocalDateTime.now();
        Long count = activityMapper.selectCount(Wrappers.<GroupActivity>lambdaQuery()
                .eq(GroupActivity::getStatus, GroupActivity.STATUS_RUNNING)
                .le(GroupActivity::getStartTime, now)
                .gt(GroupActivity::getEndTime, now));
        return count == null ? 0 : count;
    }

    public List<GroupActivity> listJoinable() {
        return activityMapper.selectJoinable(LocalDateTime.now());
    }

    /** 每分钟把到期活动置为已结束；拼团实例的解散在交易模块完成。 */
    @Scheduled(fixedDelay = 60_000)
    public void endExpiredActivities() {
        List<GroupActivity> expired = activityMapper.selectExpired(LocalDateTime.now());
        for (GroupActivity activity : expired) {
            if (activityMapper.endActivity(activity.getId()) > 0) {
                cache.evict(CACHE_PREFIX + activity.getId());
                log.info("活动到期结束 activityId={}", activity.getId());
            }
        }
    }
}
