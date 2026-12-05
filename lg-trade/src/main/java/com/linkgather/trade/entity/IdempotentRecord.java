package com.linkgather.trade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_idempotent_record")
public class IdempotentRecord {

    private Long id;
    private String bizKey;
    private String bizType;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
