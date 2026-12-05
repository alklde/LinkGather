package com.linkgather.trade.event;

import java.util.List;

public record GroupDissolvedEvent(Long activityId, Long groupInstanceId, List<String> refundOrderNos) {
}
