package com.linkgather.trade.service;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.trade.dto.PayResultVO;
import com.linkgather.trade.dto.PaymentCallbackRequest;
import com.linkgather.trade.entity.Order;
import com.linkgather.trade.entity.Payment;
import com.linkgather.trade.mapper.OrderMapper;
import com.linkgather.trade.mapper.PaymentMapper;
import com.linkgather.trade.pay.PaySigner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 模拟支付。
 *
 * <p>真实链路是：服务端调支付平台下单 → 返回二维码/收银台 → 用户付款 → 平台异步回调。
 * demo 里省掉了外部系统，但保留了最容易写错的回调语义：
 * 支付单先落库（待支付）→ 自签 HMAC 回调 → 回调处理走和线上完全相同的验签/幂等/状态机。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final OrderMapper orderMapper;
    private final PaymentMapper paymentMapper;
    private final PaymentCallbackService callbackService;
    private final PaySigner paySigner;
    private final SnowflakeIdGenerator idGenerator;

    public PayResultVO pay(Long userId, String orderNo) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND);
        }
        if (order.getStatus() == Order.STATUS_PAID) {
            throw new BizException(ResultCode.ORDER_ALREADY_PAID);
        }
        if (order.getStatus() != Order.STATUS_UNPAID) {
            throw new BizException(ResultCode.ORDER_STATUS_ILLEGAL);
        }
        Payment payment = ensurePayment(order);
        long timestamp = System.currentTimeMillis() / 1000;
        String sign = paySigner.sign(orderNo, order.getAmount(), timestamp);
        return callbackService.handle(new PaymentCallbackRequest(payment.getPayNo(), orderNo,
                order.getAmount(), timestamp, sign));
    }

    /**
     * 批次支付：购物车一次结算生成的多个订单，逐个走同一套支付回调。
     * 每一步都是独立的订单事务，某一单失败不会把已成功的单退回去。
     */
    public List<PayResultVO> payBatch(Long userId, String batchNo) {
        List<Order> orders = orderMapper.selectUnpaidByBatch(batchNo, userId);
        if (orders.isEmpty()) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND, "该批次没有待支付订单");
        }
        List<PayResultVO> results = new ArrayList<>();
        for (Order order : orders) {
            results.add(pay(userId, order.getOrderNo()));
        }
        return results;
    }

    /** 一个订单只允许一张支付单（uk_order_no），并发下靠唯一键收敛。 */
    private Payment ensurePayment(Order order) {
        Payment existing = paymentMapper.selectByOrderNo(order.getOrderNo());
        if (existing != null) {
            return existing;
        }
        Payment payment = new Payment();
        payment.setId(idGenerator.nextId());
        payment.setPayNo("P" + idGenerator.nextIdStr());
        payment.setOrderNo(order.getOrderNo());
        payment.setAmount(order.getAmount());
        payment.setChannel("mock");
        payment.setStatus(Payment.STATUS_PENDING);
        try {
            paymentMapper.insert(payment);
            return payment;
        } catch (DuplicateKeyException e) {
            return paymentMapper.selectByOrderNo(order.getOrderNo());
        }
    }
}
