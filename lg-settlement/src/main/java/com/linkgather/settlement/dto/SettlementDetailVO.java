package com.linkgather.settlement.dto;

import java.util.List;

public record SettlementDetailVO(SettlementBillVO bill, List<SettlementItemVO> items) {
}
