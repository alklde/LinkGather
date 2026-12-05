package com.linkgather.settlement.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_reconcile_record")
public class ReconcileRecord {

    private Long id;
    private Long activityId;
    private Integer redisStock;
    private Integer dbStock;
    private Integer diff;
    private LocalDateTime createTime;
}
