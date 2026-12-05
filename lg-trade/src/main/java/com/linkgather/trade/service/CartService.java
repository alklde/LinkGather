package com.linkgather.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.inventory.service.StockService;
import com.linkgather.marketing.dto.ActivityDetailVO;
import com.linkgather.marketing.dto.ActivityVO;
import com.linkgather.marketing.service.ActivityService;
import com.linkgather.trade.dto.CartAddRequest;
import com.linkgather.trade.dto.CartItemVO;
import com.linkgather.trade.dto.CartUpdateRequest;
import com.linkgather.trade.dto.CartVO;
import com.linkgather.trade.dto.CheckoutResultVO;
import com.linkgather.trade.dto.OrderCreatedVO;
import com.linkgather.trade.entity.CartItem;
import com.linkgather.trade.mapper.CartItemMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 购物车。
 *
 * <p>为什么结算按活动拆单：一个活动对应一个拼团实例，退款、超时解散都以"团"为单位，
 * 如果把多个团塞进一张订单，解散其中一个团时就无法只退部分金额。所以购物车一次结算
 * 生成多张订单，用同一个 batchNo 关联，支付页可以一次付完。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CartService {

    /** 一次结算最多 5 个活动：与下单接口 5 次/10 秒的限流对齐，避免结算到一半被限流。 */
    private static final int MAX_CHECKOUT_ITEMS = 5;
    private static final int MAX_QUANTITY = 20;
    private static final DateTimeFormatter BATCH_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final CartItemMapper cartItemMapper;
    private final ActivityService activityService;
    private final StockService stockService;
    private final OrderService orderService;
    private final SnowflakeIdGenerator idGenerator;

    public CartItemVO add(Long userId, CartAddRequest request) {
        ActivityVO activity = activityService.requireJoinable(request.activityId());
        CartItem existing = cartItemMapper.selectByUserAndActivity(userId, activity.id());
        if (existing == null) {
            CartItem item = new CartItem();
            item.setId(idGenerator.nextId());
            item.setUserId(userId);
            item.setActivityId(activity.id());
            item.setQuantity(request.quantity());
            item.setChecked(CartItem.CHECKED);
            cartItemMapper.insert(item);
        } else {
            existing.setQuantity(Math.min(MAX_QUANTITY, existing.getQuantity() + request.quantity()));
            existing.setChecked(CartItem.CHECKED);
            cartItemMapper.updateById(existing);
        }
        return toVO(cartItemMapper.selectByUserAndActivity(userId, activity.id()));
    }

    public CartVO list(Long userId) {
        List<CartItemVO> items = new ArrayList<>();
        for (CartItem item : cartItemMapper.selectByUser(userId)) {
            CartItemVO vo = toVO(item);
            if (vo != null) {
                items.add(vo);
            }
        }
        BigDecimal total = items.stream()
                .filter(CartItemVO::checked)
                .map(CartItemVO::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int checkedCount = (int) items.stream().filter(CartItemVO::checked).count();
        return new CartVO(items, total, checkedCount);
    }

    public CartItemVO update(Long userId, Long id, CartUpdateRequest request) {
        CartItem item = requireItem(userId, id);
        if (request.quantity() != null) {
            if (request.quantity() < 1 || request.quantity() > MAX_QUANTITY) {
                throw new BizException(ResultCode.PARAM_INVALID, "购买数量需在 1~20 之间");
            }
            item.setQuantity(request.quantity());
        }
        if (request.checked() != null) {
            item.setChecked(request.checked() == 1 ? CartItem.CHECKED : CartItem.UNCHECKED);
        }
        cartItemMapper.updateById(item);
        return toVO(item);
    }

    public void remove(Long userId, Long id) {
        requireItem(userId, id);
        cartItemMapper.deleteById(id);
    }

    /** 清空已勾选条目（下单成功后由结算流程调用，也提供手动入口）。 */
    public int clearChecked(Long userId) {
        return cartItemMapper.delete(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getChecked, CartItem.CHECKED));
    }

    /**
     * 结算：勾选商品按活动拆单，全部成功才清空购物车。
     * 先整体校验（活动可参与 + 库存足够），把"结算到一半失败"的概率压到最低。
     */
    public CheckoutResultVO checkout(Long userId) {
        List<CartItem> items = cartItemMapper.selectList(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getChecked, CartItem.CHECKED)
                .orderByAsc(CartItem::getId));
        if (items.isEmpty()) {
            throw new BizException(ResultCode.CART_EMPTY);
        }
        if (items.size() > MAX_CHECKOUT_ITEMS) {
            throw new BizException(ResultCode.PARAM_INVALID, "一次最多结算 5 个活动");
        }

        List<ActivityVO> activities = new ArrayList<>();
        for (CartItem item : items) {
            ActivityDetailVO detail = activityService.detail(item.getActivityId());
            if (detail == null || !detail.joinable()) {
                throw new BizException(ResultCode.ACTIVITY_CLOSED, "有活动已结束，请刷新购物车");
            }
            if (detail.remainingStock() < item.getQuantity()) {
                throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
            }
            activities.add(detail.activity());
        }

        String batchNo = "CO" + LocalDateTime.now().format(BATCH_TIME) + idGenerator.nextIdStr().substring(8);
        List<OrderCreatedVO> orders = new ArrayList<>();
        List<ActivityVO> created = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        try {
            for (int i = 0; i < items.size(); i++) {
                ActivityVO activity = activities.get(i);
                CartItem item = items.get(i);
                OrderCreatedVO order = orderService.submit(userId, activity.id(), item.getQuantity(), batchNo);
                orders.add(order);
                created.add(activity);
                total = total.add(activity.groupPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            }
        } catch (RuntimeException e) {
            // 兜底补偿：把已经扣掉的库存还回去。已发布的订单会由超时关单流程关闭，
            // 库存回滚有总库存上限，不会把 Redis 库存刷超。
            log.error("购物车结算失败，补偿已扣库存 batchNo={}", batchNo, e);
            for (int i = 0; i < created.size(); i++) {
                ActivityVO activity = created.get(i);
                try {
                    stockService.rollback(activity.id(), activity.skuId(), orders.get(i).orderNo(),
                            items.get(i).getQuantity(), activity.totalStock());
                } catch (RuntimeException ex) {
                    log.error("补偿库存失败 orderNo={}", orders.get(i).orderNo(), ex);
                }
            }
            throw e;
        }

        items.forEach(item -> cartItemMapper.deleteById(item.getId()));
        log.info("购物车结算完成 userId={}, batchNo={}, 订单数={}, total={}", userId, batchNo, orders.size(), total);
        return new CheckoutResultVO(batchNo, total, orders);
    }

    private CartItem requireItem(Long userId, Long id) {
        CartItem item = cartItemMapper.selectById(id);
        if (item == null || !item.getUserId().equals(userId)) {
            throw new BizException(ResultCode.CART_ITEM_NOT_FOUND);
        }
        return item;
    }

    private CartItemVO toVO(CartItem item) {
        ActivityDetailVO detail = activityService.detail(item.getActivityId());
        if (detail == null) {
            return null;
        }
        ActivityVO activity = detail.activity();
        BigDecimal amount = activity.groupPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return new CartItemVO(item.getId(), activity.id(), activity.title(), activity.skuId(),
                activity.groupPrice(), item.getQuantity(), amount,
                item.getChecked() != null && item.getChecked() == CartItem.CHECKED,
                detail.remainingStock(), detail.joinable());
    }
}
