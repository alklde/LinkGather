package com.linkgather.user.dto;

import com.linkgather.user.entity.Leader;

import java.math.BigDecimal;

public record LeaderVO(Long id, Long userId, String realName, String phone,
                       BigDecimal commissionRate, Integer status) {

    public static LeaderVO of(Leader leader) {
        return new LeaderVO(leader.getId(), leader.getUserId(), leader.getRealName(),
                leader.getPhone(), leader.getCommissionRate(), leader.getStatus());
    }
}
