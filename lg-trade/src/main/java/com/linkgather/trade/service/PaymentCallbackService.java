package com.linkgather.trade.service;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.common.tx.AfterCommit;
import com.linkgather.marketing.service.CouponService;
import com.linkgather.trade.dto.GroupVO;
import com.linkgather.trade.dto.PaymentCallbackRequest;
import com.linkgather.trade.dto.PayResultVO;
import com.linkgather.trade.entity.GroupInstance;
import com.linkgather.trade.entity.IdempotentRecord;
import com.linkgather.trade.entity.Order;
import com.linkgather.trade.event.OrderPaidEvent;
import com.linkgather.trade.entity.Payment;
import com.linkgather.trade.mapper.GroupInstanceMapper;
import com.linkgather.trade.mapper.IdempotentRecordMapper;
import com.linkgather.trade.mapper.OrderMapper;
import com.linkgather.trade.mapper.PaymentMapper;
import com.linkgather.trade.pay.PaySigner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 支付回调处理。
 *
 * <p>四道防线，顺序不能乱：</p>
 * <ol>
 *   <li><b>验签</b>：HMAC 不对直接拒，防止伪造"已支付"通知；</li>
 *   <li><b>幂等表</b>：t_idempotent_record 唯一键，重复通知只处理一次；</li>
 *   <li><b>状态机</b>：markPaid 带 status = 0 条件，并发回调只有一个能改成功；</li>
 *   <li><b>补偿</b>：订单此时已被关单（用户超时后才付钱），直接退款，不复活订单。</li>
 * </ol>
 *
 * <p>整个方法在一个事务里：订单状态、支付单、拼团成员数要么一起成功，要么一起回滚。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentCallbackService {

    private final OrderMapper orderMapper;
    private final PaymentMapper paymentMapper;
    private final GroupInstanceMapper groupMapper;
    private final IdempotentRecordMapper idempotentRecordMapper;
    private final GroupService groupService;
    private final PaySigner paySigner;
    private final CouponService couponService;
    private final SnowflakeIdGenerator idGenerator;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public PayResultVO handle(PaymentCallbackRequest request) {
        if (!paySigner.verify(request.orderNo(), request.amount(), request.timestamp(), request.sign())) {
            log.warn("支付回调验签失败 orderNo={}", request.orderNo());
            throw new BizException(ResultCode.PAY_CALLBACK_SIGN_INVALID);
        }
        Payment payment = paymentMapper.selectByPayNo(request.payNo());
        if (payment == null) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND, "支付单不存在");
        }
        if (!markProcessed(request.payNo())) {
            // 重复通知：用加锁读，避免 REPEATABLE READ 下读到本事务开始前的旧快照
            Order latest = orderMapper.selectByOrderNoForUpdate(request.orderNo());
            log.info("重复支付回调，直接返回当前状态 payNo={}, status={}", request.payNo(),
                    latest == null ? null : latest.getStatus());
            return currentResult(request, latest);
        }
        Order order = orderMapper.selectByOrderNoForUpdate(request.orderNo());
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND);
        }
        if (order.getAmount().compareTo(request.amount()) != 0) {
            throw new BizException(ResultCode.PAY_CALLBACK_SIGN_INVALID, "回调金额与订单金额不一致");
        }

        LocalDateTime now = LocalDateTime.now();
        paymentMapper.markSuccess(request.payNo(), now);
        if (orderMapper.markPaid(request.orderNo(), now) == 0) {
            Order latest = orderMapper.selectByOrderNoForUpdate(request.orderNo());
            if (latest.getStatus() == Order.STATUS_CANCELLED) {
                // 已关单却又收到支付：钱照收、单退掉，绝不让已超时订单变成有效订单
                orderMapper.markRefunded(request.orderNo());
                couponService.releaseByOrderNo(request.orderNo());
                log.warn("订单已关闭后收到支付，已自动退款 orderNo={}", request.orderNo());
                return new PayResultVO(request.payNo(), request.orderNo(), request.amount(), false, null);
            }
            return currentResult(request, latest);
        }

        Order paid = orderMapper.selectByOrderNo(request.orderNo());
        GroupVO group = groupService.join(paid);
        log.info("支付成功 orderNo={}, groupInstanceId={}, groupStatus={}",
                request.orderNo(), group.groupInstanceId(), group.status());
        AfterCommit.run(() -> eventPublisher.publishEvent(
                new OrderPaidEvent(paid.getOrderNo(), paid.getUserId(), paid.getActivityId(), paid.getAmount())));
        return new PayResultVO(request.payNo(), request.orderNo(), request.amount(), true, group.status());
    }

    private boolean markProcessed(String payNo) {
        IdempotentRecord record = new IdempotentRecord();
        record.setId(idGenerator.nextId());
        record.setBizKey("pay:" + payNo);
        record.setBizType("PAY_CALLBACK");
        try {
            idempotentRecordMapper.insert(record);
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    private PayResultVO currentResult(PaymentCallbackRequest request, Order order) {
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND);
        }
        Integer groupStatus = null;
        if (order.getGroupInstanceId() != null) {
            GroupInstance group = groupMapper.selectById(order.getGroupInstanceId());
            groupStatus = group == null ? null : group.getStatus();
        }
        boolean paid = order.getStatus() == Order.STATUS_PAID || order.getStatus() == Order.STATUS_VERIFIED;
        return new PayResultVO(request.payNo(), request.orderNo(), order.getAmount(), paid, groupStatus);
    }
}
