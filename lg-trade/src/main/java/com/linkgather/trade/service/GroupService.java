package com.linkgather.trade.service;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.common.mq.EventPublisher;
import com.linkgather.common.tx.AfterCommit;
import com.linkgather.inventory.service.StockService;
import com.linkgather.marketing.dto.ActivityVO;
import com.linkgather.marketing.service.ActivityService;
import com.linkgather.marketing.service.CouponService;
import com.linkgather.trade.dto.GroupVO;
import com.linkgather.trade.entity.GroupInstance;
import com.linkgather.trade.entity.Order;
import com.linkgather.trade.event.GroupDissolvedEvent;
import com.linkgather.trade.event.GroupSuccessEvent;
import com.linkgather.trade.mapper.GroupInstanceMapper;
import com.linkgather.trade.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 拼团实例。
 *
 * <p>成员数用 "UPDATE ... SET member_count = member_count + 1 WHERE status = 0" 的原子自增，
 * 并用 SELECT ... FOR UPDATE 先锁住实例行，保证"第 N 个成员"唯一（不会两个人同时成为成团者）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GroupService {

    public static final String TOPIC_GROUP_SUCCESS = "group.success";
    public static final String TOPIC_GROUP_DISSOLVED = "group.dissolved";

    private final GroupInstanceMapper groupMapper;
    private final OrderMapper orderMapper;
    private final ActivityService activityService;
    private final CouponService couponService;
    private final StockService stockService;
    private final EventPublisher eventPublisher;
    private final SnowflakeIdGenerator idGenerator;

    /** 支付成功后加入拼团（在支付事务内调用）。 */
    @Transactional
    public GroupVO join(Order order) {
        GroupInstance group = groupMapper.selectByActivityIdForUpdate(order.getActivityId());
        if (group == null) {
            group = createLazily(order);
        }
        if (group.getStatus() == GroupInstance.STATUS_DISSOLVED) {
            throw new BizException(ResultCode.GROUP_DISSOLVED);
        }
        if (group.getStatus() == GroupInstance.STATUS_SUCCESS) {
            throw new BizException(ResultCode.ORDER_STATUS_ILLEGAL, "拼团已满员");
        }
        if (groupMapper.incrementMembers(group.getId()) == 0) {
            throw new BizException(ResultCode.ORDER_STATUS_ILLEGAL, "拼团状态已变更，请重试");
        }
        orderMapper.bindGroup(order.getOrderNo(), group.getId());

        GroupInstance current = groupMapper.selectById(group.getId());
        if (current.getMemberCount() >= current.getTargetMembers()
                && groupMapper.markSuccess(group.getId(), LocalDateTime.now()) > 0) {
            log.info("拼团成团 groupInstanceId={}, memberCount={}", current.getId(), current.getMemberCount());
            AfterCommit.run(() -> eventPublisher.publish(TOPIC_GROUP_SUCCESS,
                    new GroupSuccessEvent(current.getActivityId(), current.getId(), current.getMemberCount())));
            AfterCommit.run(() -> activityService.incrHeat(current.getActivityId()));
        }
        return GroupVO.of(current);
    }

    private GroupInstance createLazily(Order order) {
        ActivityVO activity = activityService.requireJoinable(order.getActivityId());
        GroupInstance group = new GroupInstance();
        group.setId(idGenerator.nextId());
        group.setActivityId(order.getActivityId());
        group.setTargetMembers(activity.targetMembers());
        group.setMemberCount(0);
        group.setStatus(GroupInstance.STATUS_JOINING);
        group.setDeadline(activity.endTime());
        try {
            groupMapper.insert(group);
            return group;
        } catch (DuplicateKeyException e) {
            // 并发下另一个请求已创建，重新加锁读取
            GroupInstance existing = groupMapper.selectByActivityIdForUpdate(order.getActivityId());
            if (existing == null) {
                throw e;
            }
            return existing;
        }
    }

    public GroupVO byActivity(Long activityId) {
        GroupInstance group = groupMapper.selectByActivityId(activityId);
        return group == null ? null : GroupVO.of(group);
    }

    /**
     * 到期未成团：解散并把已支付订单退款、回滚库存。
     * 用"UPDATE ... WHERE status = 0"抢占解散权，多实例调度也不会重复处理。
     */
    @Transactional
    public void dissolve(Long groupId) {
        GroupInstance group = groupMapper.selectById(groupId);
        if (group == null || group.getStatus() != GroupInstance.STATUS_JOINING) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        if (group.getDeadline().isAfter(now)) {
            return;
        }
        if (groupMapper.markDissolved(groupId, now) == 0) {
            return;
        }
        List<Order> paidOrders = orderMapper.selectPaidByGroup(groupId);
        List<String> refunded = new ArrayList<>();
        List<Order> toRollback = new ArrayList<>();
        for (Order order : paidOrders) {
            if (orderMapper.markRefunded(order.getOrderNo()) > 0) {
                refunded.add(order.getOrderNo());
                toRollback.add(order);
            }
        }
        if (!refunded.isEmpty()) {
            AfterCommit.run(() -> toRollback.forEach(order ->
                    stockService.rollback(order.getActivityId(), order.getSkuId(), order.getOrderNo(),
                            order.getQuantity(), totalStockOf(order.getActivityId()))));
            AfterCommit.run(() -> refunded.forEach(orderNo -> couponService.releaseByOrderNo(orderNo)));
            AfterCommit.run(() -> eventPublisher.publish(TOPIC_GROUP_DISSOLVED,
                    new GroupDissolvedEvent(group.getActivityId(), groupId, refunded)));
            log.info("拼团解散 groupInstanceId={}, 退款订单数={}", groupId, refunded.size());
        }
    }

    private int totalStockOf(Long activityId) {
        var detail = activityService.detail(activityId);
        return detail == null ? Integer.MAX_VALUE : detail.activity().totalStock();
    }
}
