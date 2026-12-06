package com.linkgather.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.common.mq.DelayQueueService;
import com.linkgather.common.mq.EventPublisher;
import com.linkgather.common.ratelimit.RateLimiterService;
import com.linkgather.common.tx.AfterCommit;
import com.linkgather.inventory.service.StockService;
import com.linkgather.marketing.dto.ActivityVO;
import com.linkgather.marketing.service.ActivityService;
import com.linkgather.marketing.service.CouponService;
import com.linkgather.trade.config.TradeProperties;
import com.linkgather.trade.dto.AdminOrderVO;
import com.linkgather.trade.dto.CreateOrderRequest;
import com.linkgather.trade.dto.OrderCreatedVO;
import com.linkgather.trade.dto.OrderVO;
import com.linkgather.trade.entity.Order;
import com.linkgather.trade.event.OrderCreateEvent;
import com.linkgather.trade.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 订单。
 *
 * <p>下单链路：</p>
 * <pre>
 * 限流 → 校验活动可参与 → 生成订单号 → Redis Lua 扣库存 → 发 order.create 事件（异步落库）
 * </pre>
 * <p>扣库存与落库拆开：秒杀式流量由 Redis 承担，MySQL 通过事件队列按自己的节奏写入。
 * 落库失败重试耗尽时库存不会自动回滚，靠 t_stock_log 与 Redis 对账任务兜底。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    public static final String TOPIC_ORDER_CREATE = "order.create";
    public static final String QUEUE_ORDER_CLOSE = "lg:delay:order-close";

    private static final DateTimeFormatter ORDER_NO_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter CSV_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OrderMapper orderMapper;
    private final CouponService couponService;
    private final ActivityService activityService;
    private final StockService stockService;
    private final EventPublisher eventPublisher;
    private final DelayQueueService delayQueueService;
    private final RateLimiterService rateLimiterService;
    private final SnowflakeIdGenerator idGenerator;
    private final TradeProperties properties;
    private final TransactionTemplate transactionTemplate;

    /** 直接购买单个活动：同步扣库存，异步落库。 */
    public OrderCreatedVO submit(Long userId, CreateOrderRequest request) {
        return submit(userId, request.activityId(), request.quantity(), request.couponId(), null);
    }

    /**
     * 提交订单：同步扣库存，异步落库。
     *
     * <p>购物车一次结算会按活动拆成多个订单、共用同一个 batchNo：
     * 一个活动对应一个拼团实例，退款/解散都以团为单位，因此不能把多个团塞进一张订单。</p>
     */
    public OrderCreatedVO submit(Long userId, Long activityId, Integer quantity, String batchNo) {
        return submit(userId, activityId, quantity, null, batchNo);
    }

    public OrderCreatedVO submit(Long userId, Long activityId, Integer quantity, Long couponId, String batchNo) {
        if (!rateLimiterService.tryAcquire("lg:rate:order:" + userId,
                properties.getOrderRateLimit(), properties.getOrderRateWindowSeconds() * 1000L)) {
            throw new BizException(ResultCode.RATE_LIMITED);
        }
        ActivityVO activity = activityService.requireJoinable(activityId);
        BigDecimal gross = activity.groupPrice().multiply(BigDecimal.valueOf(quantity));
        String orderNo = generateOrderNo();

        // 先占券再扣库存：券的 CAS 与订单号绑定，失败时按订单号退回
        BigDecimal discount = BigDecimal.ZERO;
        if (couponId != null) {
            discount = couponService.use(userId, couponId, orderNo, gross);
        }
        BigDecimal amount = gross.subtract(discount);

        try {
            stockService.deduct(activity.id(), activity.skuId(), orderNo, quantity);
        } catch (RuntimeException e) {
            if (couponId != null) {
                couponService.releaseByOrderNo(orderNo);
            }
            throw e;
        }

        OrderCreateEvent event = new OrderCreateEvent(orderNo, userId, activity.id(), activity.skuId(),
                quantity, amount, activity.targetMembers(), activity.totalStock(), activity.endTime(), batchNo,
                couponId, discount);
        try {
            eventPublisher.publish(TOPIC_ORDER_CREATE, event);
        } catch (RuntimeException e) {
            // 事件没发出去，订单不会落库，库存必须立刻还回去，否则就漏了
            log.error("下单事件发布失败，回滚库存 orderNo={}", orderNo, e);
            stockService.rollback(activity.id(), activity.skuId(), orderNo, quantity, activity.totalStock());
            if (couponId != null) {
                couponService.releaseByOrderNo(orderNo);
            }
            throw new BizException(ResultCode.SYSTEM_ERROR);
        }
        log.info("下单成功 orderNo={}, userId={}, activityId={}, amount={}, discount={}, batchNo={}",
                orderNo, userId, activity.id(), amount, discount, batchNo);
        return new OrderCreatedVO(orderNo, LocalDateTime.now().plusMinutes(properties.getPayTimeoutMinutes()));
    }

    /**
     * 消费下单事件：落库 + 注册超时关单任务。
     * 幂等：先按订单号查一次，再靠唯一键兜底（消费者重投时不重复建单）。
     */
    @Transactional
    public void accept(OrderCreateEvent event) {
        if (orderMapper.countByOrderNo(event.orderNo()) > 0) {
            log.info("订单已存在，跳过重复消费 orderNo={}", event.orderNo());
            return;
        }
        Order order = new Order();
        order.setId(idGenerator.nextId());
        order.setOrderNo(event.orderNo());
        order.setBatchNo(event.batchNo());
        order.setUserId(event.userId());
        order.setActivityId(event.activityId());
        order.setSkuId(event.skuId());
        order.setQuantity(event.quantity());
        order.setAmount(event.amount());
        order.setCouponId(event.couponId());
        order.setDiscountAmount(event.discountAmount() == null ? BigDecimal.ZERO : event.discountAmount());
        order.setStatus(Order.STATUS_UNPAID);
        order.setVerifyCode(randomVerifyCode());
        order.setVersion(0);
        try {
            orderMapper.insert(order);
        } catch (DuplicateKeyException e) {
            log.info("订单号已存在，忽略 orderNo={}", event.orderNo());
            return;
        }
        AfterCommit.run(() -> delayQueueService.offer(QUEUE_ORDER_CLOSE, event.orderNo(),
                properties.getPayTimeoutMinutes(), TimeUnit.MINUTES));
        log.info("订单落库 orderNo={}", event.orderNo());
    }

    /** 关闭超时未支付订单。条件更新抢占，返回是否真的关闭了。 */
    public boolean closeIfUnpaid(String orderNo) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if (order == null || order.getStatus() != Order.STATUS_UNPAID) {
            return false;
        }
        Boolean closed = transactionTemplate.execute(status ->
                orderMapper.markClosed(orderNo, LocalDateTime.now()) > 0);
        if (!Boolean.TRUE.equals(closed)) {
            return false;
        }
        // 事务外回滚库存：事务已提交，库存回滚失败可以靠对账任务修复
        stockService.rollback(order.getActivityId(), order.getSkuId(), orderNo,
                order.getQuantity(), totalStockOf(order.getActivityId()));
        couponService.releaseByOrderNo(orderNo);
        log.info("订单超时关闭 orderNo={}", orderNo);
        return true;
    }

    /** 兜底：延迟队列丢消息时，扫描库里超时未支付的订单。 */
    public void closeExpiredUnpaid() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(properties.getPayTimeoutMinutes());
        List<String> orderNos = orderMapper.selectUnpaidBefore(deadline, 100);
        for (String orderNo : orderNos) {
            try {
                closeIfUnpaid(orderNo);
            } catch (RuntimeException e) {
                log.error("兜底关单失败 orderNo={}", orderNo, e);
            }
        }
    }

    /**
     * 用户主动取消未支付订单：CAS 关单成功才回滚库存。
     * 延迟队列里那条关单任务之后仍会触发，但 closeIfUnpaid 只对 status=0 的订单生效，不会二次回滚。
     */
    @Transactional
    public OrderVO cancel(Long userId, String orderNo) {
        Order order = requireOwned(userId, orderNo);
        if (order.getStatus() != Order.STATUS_UNPAID) {
            throw new BizException(ResultCode.ORDER_STATUS_ILLEGAL, "只有待支付订单可以取消");
        }
        if (orderMapper.markClosed(orderNo, LocalDateTime.now()) == 0) {
            throw new BizException(ResultCode.ORDER_STATUS_ILLEGAL, "订单状态已变更，请刷新后重试");
        }
        AfterCommit.run(() -> stockService.rollback(order.getActivityId(), order.getSkuId(), orderNo,
                order.getQuantity(), totalStockOf(order.getActivityId())));
        AfterCommit.run(() -> couponService.releaseByOrderNo(orderNo));
        log.info("用户取消订单 orderNo={}, userId={}", orderNo, userId);
        return OrderVO.of(orderMapper.selectByOrderNo(orderNo));
    }

    public OrderVO detail(Long userId, String orderNo) {
        return OrderVO.of(requireOwned(userId, orderNo));
    }

    public PageResult<OrderVO> page(Long userId, Integer status, long pageNo, long pageSize) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .eq(status != null, Order::getStatus, status)
                .orderByDesc(Order::getId);
        Page<Order> page = orderMapper.selectPage(Page.of(pageNo, pageSize), wrapper);
        List<OrderVO> records = page.getRecords().stream().map(OrderVO::of).toList();
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }

    // ---------- 管理端 ----------

    public PageResult<AdminOrderVO> adminPage(Integer status, String orderNo, Long userId,
                                              long pageNo, long pageSize) {
        Page<Order> page = orderMapper.selectPage(Page.of(pageNo, pageSize), adminQuery(status, orderNo, userId));
        List<AdminOrderVO> records = page.getRecords().stream().map(AdminOrderVO::of).toList();
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }

    public AdminOrderVO adminDetail(String orderNo) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND);
        }
        return AdminOrderVO.of(order);
    }

    /**
     * 订单导出 CSV：最多 5000 行，带 UTF-8 BOM，Excel 直接打开不乱码。
     * 文本字段做引号转义，避免状态文案里的逗号截断列。
     */
    public String exportCsv(Integer status, String orderNo, Long userId) {
        List<Order> orders = orderMapper.selectList(adminQuery(status, orderNo, userId).last("LIMIT 5000"));
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("订单号,批次号,用户ID,活动ID,拼团ID,数量,金额,状态,下单时间,支付时间,核销时间\n");
        for (Order order : orders) {
            sb.append(csv(order.getOrderNo())).append(',')
                    .append(csv(order.getBatchNo())).append(',')
                    .append(order.getUserId()).append(',')
                    .append(order.getActivityId()).append(',')
                    .append(order.getGroupInstanceId() == null ? "" : order.getGroupInstanceId()).append(',')
                    .append(order.getQuantity()).append(',')
                    .append(order.getAmount()).append(',')
                    .append(csv(OrderVO.statusText(order.getStatus()))).append(',')
                    .append(csv(formatTime(order.getCreateTime()))).append(',')
                    .append(csv(formatTime(order.getPayTime()))).append(',')
                    .append(csv(formatTime(order.getVerifyTime()))).append('\n');
        }
        return sb.toString();
    }

    private LambdaQueryWrapper<Order> adminQuery(Integer status, String orderNo, Long userId) {
        return new LambdaQueryWrapper<Order>()
                .eq(status != null, Order::getStatus, status)
                .eq(orderNo != null && !orderNo.isBlank(), Order::getOrderNo, orderNo)
                .eq(userId != null, Order::getUserId, userId)
                .orderByDesc(Order::getId);
    }

    private static String csv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static String formatTime(LocalDateTime time) {
        return time == null ? "" : time.format(CSV_TIME);
    }

    public Order requireOwned(Long userId, String orderNo) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND);
        }
        return order;
    }

    private int totalStockOf(Long activityId) {
        var detail = activityService.detail(activityId);
        return detail == null ? Integer.MAX_VALUE : detail.activity().totalStock();
    }

    private String generateOrderNo() {
        return "O" + LocalDateTime.now().format(ORDER_NO_TIME) + idGenerator.nextIdStr().substring(8);
    }

    private String randomVerifyCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }
}
