package com.linkgather.trade.dto;

import com.linkgather.trade.entity.GroupInstance;

import java.time.LocalDateTime;

public record GroupVO(Long groupInstanceId, Long activityId, Integer memberCount, Integer targetMembers,
                      Integer status, String statusText, LocalDateTime deadline) {

    public static GroupVO of(GroupInstance group) {
        return new GroupVO(group.getId(), group.getActivityId(), group.getMemberCount(),
                group.getTargetMembers(), group.getStatus(), statusText(group.getStatus()), group.getDeadline());
    }

    private static String statusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case GroupInstance.STATUS_JOINING -> "拼团中";
            case GroupInstance.STATUS_SUCCESS -> "已成团";
            case GroupInstance.STATUS_DISSOLVED -> "已解散";
            default -> "未知";
        };
    }
}
