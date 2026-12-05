package com.linkgather.settlement.dto;

/** 库存对账结果：diff != 0 时已用 DB 口径修正 Redis。 */
public record ReconcileResultVO(Long activityId, int redisStock, int dbStock, int diff, boolean repaired) {
}
