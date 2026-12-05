package com.linkgather.trade.dto;

import jakarta.validation.constraints.Size;

/** 退款申请：订单必须已支付且未核销。 */
public record RefundApplyRequest(@Size(max = 200, message = "退款原因最多 200 字") String reason) {
}
