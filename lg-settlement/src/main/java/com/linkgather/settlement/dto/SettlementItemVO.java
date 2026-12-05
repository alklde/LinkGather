package com.linkgather.settlement.dto;

import com.linkgather.settlement.entity.SettlementItem;

import java.math.BigDecimal;

public record SettlementItemVO(String orderNo, BigDecimal amount, BigDecimal commission) {

    public static SettlementItemVO of(SettlementItem item) {
        return new SettlementItemVO(item.getOrderNo(), item.getAmount(), item.getCommission());
    }
}
