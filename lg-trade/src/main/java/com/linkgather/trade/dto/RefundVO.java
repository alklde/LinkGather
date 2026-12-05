package com.linkgather.trade.dto;

import com.linkgather.trade.entity.Refund;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RefundVO(String refundNo, String orderNo, Long userId, BigDecimal amount, String reason,
                       Integer status, String statusText, Long auditBy, LocalDateTime auditTime,
                       LocalDateTime createTime) {

    public static RefundVO of(Refund refund) {
        return new RefundVO(refund.getRefundNo(), refund.getOrderNo(), refund.getUserId(),
                refund.getAmount(), refund.getReason(), refund.getStatus(), statusText(refund.getStatus()),
                refund.getAuditBy(), refund.getAuditTime(), refund.getCreateTime());
    }

    public static String statusText(Integer status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case Refund.STATUS_PENDING -> "待审核";
            case Refund.STATUS_REFUNDED -> "已退款";
            case Refund.STATUS_REJECTED -> "已驳回";
            default -> "未知";
        };
    }
}
