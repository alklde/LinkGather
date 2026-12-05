package com.linkgather.fulfillment.dto;

import com.linkgather.fulfillment.entity.VerifyRecord;

import java.time.LocalDateTime;

public record VerifyRecordVO(Long id, String orderNo, String verifyCode, Long operatorId,
                             LocalDateTime createTime) {

    public static VerifyRecordVO of(VerifyRecord record) {
        return new VerifyRecordVO(record.getId(), record.getOrderNo(), record.getVerifyCode(),
                record.getOperatorId(), record.getCreateTime());
    }
}
