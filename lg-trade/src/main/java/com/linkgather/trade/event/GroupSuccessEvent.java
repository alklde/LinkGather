package com.linkgather.trade.event;

public record GroupSuccessEvent(Long activityId, Long groupInstanceId, Integer memberCount) {
}
