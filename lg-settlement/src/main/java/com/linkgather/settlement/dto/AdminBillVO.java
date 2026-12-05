package com.linkgather.settlement.dto;

import com.linkgather.settlement.entity.SettlementBill;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 管理端账单视图：比团长端多出 leaderId，便于按团长核对。
 */
public record AdminBillVO(String billNo, Long leaderId, LocalDate periodStart, LocalDate periodEnd,
                          Integer orderCount, BigDecimal totalAmount, BigDecimal commissionRate,
                          BigDecimal commission, Integer status, String statusText) {

    public static AdminBillVO of(SettlementBill bill) {
        return new AdminBillVO(bill.getBillNo(), bill.getLeaderId(), bill.getPeriodStart(),
                bill.getPeriodEnd(), bill.getOrderCount(), bill.getTotalAmount(),
                bill.getCommissionRate(), bill.getCommission(), bill.getStatus(),
                bill.getStatus() == SettlementBill.STATUS_SETTLED ? "已结算" : "待结算");
    }
}
