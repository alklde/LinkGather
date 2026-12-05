package com.linkgather.settlement.dto;

import com.linkgather.settlement.entity.SettlementBill;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SettlementBillVO(String billNo, LocalDate periodStart, LocalDate periodEnd, Integer orderCount,
                               BigDecimal totalAmount, BigDecimal commissionRate, BigDecimal commission,
                               Integer status, String statusText) {

    public static SettlementBillVO of(SettlementBill bill) {
        return new SettlementBillVO(bill.getBillNo(), bill.getPeriodStart(), bill.getPeriodEnd(),
                bill.getOrderCount(), bill.getTotalAmount(), bill.getCommissionRate(), bill.getCommission(),
                bill.getStatus(), bill.getStatus() == SettlementBill.STATUS_SETTLED ? "已结算" : "待结算");
    }
}
