package com.linkgather.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.common.tx.AfterCommit;
import com.linkgather.inventory.service.StockService;
import com.linkgather.marketing.service.ActivityService;
import com.linkgather.marketing.service.CouponService;
import com.linkgather.trade.dto.RefundVO;
import com.linkgather.trade.entity.Order;
import com.linkgather.trade.entity.Refund;
import com.linkgather.trade.mapper.GroupInstanceMapper;
import com.linkgather.trade.mapper.OrderMapper;
import com.linkgather.trade.mapper.RefundMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 退款：用户申请 → 管理员审核。
 *
 * <p>只允许「已支付且未核销」的订单退款；退款通过时：</p>
 * <ol>
 *   <li>退款单 CAS 待审核 → 已退款（防重复点击）；</li>
 *   <li>订单 CAS 已支付 → 已退款；</li>
 *   <li>事务提交后回滚 Redis 库存，并写一条 ROLLBACK 流水（唯一键保证只回滚一次）；</li>
 *   <li>如果订单还挂在拼团中，把团员数退回去；已成团的团保留历史人数。</li>
 * </ol>
 * <p>如果订单已经被「拼团超时解散」流程退过款，这里直接把退款单置为已退款，不再二次回滚库存。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    private static final DateTimeFormatter REFUND_NO_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final RefundMapper refundMapper;
    private final OrderMapper orderMapper;
    private final GroupInstanceMapper groupInstanceMapper;
    private final OrderService orderService;
    private final StockService stockService;
    private final ActivityService activityService;
    private final CouponService couponService;
    private final SnowflakeIdGenerator idGenerator;

    @Transactional
    public RefundVO apply(Long userId, String orderNo, String reason) {
        Order order = orderService.requireOwned(userId, orderNo);
        if (order.getStatus() == Order.STATUS_VERIFIED) {
            throw new BizException(ResultCode.ORDER_ALREADY_VERIFIED);
        }
        if (order.getStatus() != Order.STATUS_PAID) {
            throw new BizException(ResultCode.ORDER_STATUS_ILLEGAL, "只有已支付且未核销的订单可以申请退款");
        }
        if (refundMapper.selectByOrderNo(orderNo) != null) {
            throw new BizException(ResultCode.DUPLICATE_REQUEST, "该订单已有退款记录");
        }
        Refund refund = new Refund();
        refund.setId(idGenerator.nextId());
        refund.setRefundNo("R" + LocalDateTime.now().format(REFUND_NO_TIME)
                + idGenerator.nextIdStr().substring(8));
        refund.setOrderNo(orderNo);
        refund.setUserId(userId);
        refund.setAmount(order.getAmount());
        refund.setReason(reason);
        refund.setStatus(Refund.STATUS_PENDING);
        try {
            refundMapper.insert(refund);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.DUPLICATE_REQUEST, "该订单已有退款记录");
        }
        log.info("退款申请 refundNo={}, orderNo={}, amount={}", refund.getRefundNo(), orderNo, refund.getAmount());
        return RefundVO.of(refundMapper.selectByRefundNo(refund.getRefundNo()));
    }

    public PageResult<RefundVO> pageMine(Long userId, Integer status, long pageNo, long pageSize) {
        Page<Refund> page = refundMapper.selectPage(Page.of(pageNo, pageSize),
                new LambdaQueryWrapper<Refund>()
                        .eq(Refund::getUserId, userId)
                        .eq(status != null, Refund::getStatus, status)
                        .orderByDesc(Refund::getId));
        List<RefundVO> records = page.getRecords().stream().map(RefundVO::of).toList();
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }

    // ---------- 管理端 ----------

    public PageResult<RefundVO> adminPage(Integer status, long pageNo, long pageSize) {
        Page<Refund> page = refundMapper.selectPage(Page.of(pageNo, pageSize),
                new LambdaQueryWrapper<Refund>()
                        .eq(status != null, Refund::getStatus, status)
                        .orderByDesc(Refund::getId));
        List<RefundVO> records = page.getRecords().stream().map(RefundVO::of).toList();
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }

    /**
     * 审核通过：退款单与订单两个状态机各自 CAS，事务内完成；库存回滚放到提交之后，
     * 回滚失败不影响退款单状态，可靠对账任务修复。
     */
    @Transactional
    public RefundVO approve(Long adminId, String refundNo) {
        Refund refund = requireRefund(refundNo);
        if (refund.getStatus() != Refund.STATUS_PENDING) {
            throw new BizException(ResultCode.ORDER_STATUS_ILLEGAL, "退款单已被处理");
        }
        LocalDateTime now = LocalDateTime.now();
        if (refundMapper.markStatus(refundNo, Refund.STATUS_PENDING, Refund.STATUS_REFUNDED, adminId, now) == 0) {
            throw new BizException(ResultCode.ORDER_STATUS_ILLEGAL, "退款单已被处理");
        }
        Order order = orderMapper.selectByOrderNoForUpdate(refund.getOrderNo());
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND);
        }
        if (order.getStatus() == Order.STATUS_REFUNDED) {
            // 拼团解散流程已经退过款，这里不再二次回滚库存
            log.info("订单已被解散流程退款，退款单直接置为已退款 refundNo={}, orderNo={}",
                    refundNo, order.getOrderNo());
            return RefundVO.of(refundMapper.selectByRefundNo(refundNo));
        }
        if (order.getStatus() != Order.STATUS_PAID
                || orderMapper.markRefundedFromPaid(order.getOrderNo()) == 0) {
            throw new BizException(ResultCode.ORDER_STATUS_ILLEGAL, "订单当前状态不可退款");
        }
        if (order.getGroupInstanceId() != null) {
            groupInstanceMapper.decrementMembers(order.getGroupInstanceId());
        }
        AfterCommit.run(() -> stockService.rollback(order.getActivityId(), order.getSkuId(),
                order.getOrderNo(), order.getQuantity(), totalStockOf(order.getActivityId())));
        AfterCommit.run(() -> couponService.releaseByOrderNo(order.getOrderNo()));
        log.info("退款通过 refundNo={}, orderNo={}, adminId={}", refundNo, order.getOrderNo(), adminId);
        return RefundVO.of(refundMapper.selectByRefundNo(refundNo));
    }

    public RefundVO reject(Long adminId, String refundNo) {
        Refund refund = requireRefund(refundNo);
        if (refundMapper.markStatus(refundNo, Refund.STATUS_PENDING, Refund.STATUS_REJECTED, adminId,
                LocalDateTime.now()) == 0) {
            throw new BizException(ResultCode.ORDER_STATUS_ILLEGAL, "退款单已被处理");
        }
        log.info("退款驳回 refundNo={}, adminId={}", refundNo, adminId);
        return RefundVO.of(refundMapper.selectByRefundNo(refundNo));
    }

    public RefundVO detail(Long userId, String refundNo) {
        Refund refund = requireRefund(refundNo);
        if (!refund.getUserId().equals(userId)) {
            throw new BizException(ResultCode.REFUND_NOT_FOUND);
        }
        return RefundVO.of(refund);
    }

    private Refund requireRefund(String refundNo) {
        Refund refund = refundMapper.selectByRefundNo(refundNo);
        if (refund == null) {
            throw new BizException(ResultCode.REFUND_NOT_FOUND);
        }
        return refund;
    }

    private int totalStockOf(Long activityId) {
        var detail = activityService.detail(activityId);
        return detail == null ? Integer.MAX_VALUE : detail.activity().totalStock();
    }
}
