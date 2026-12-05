package com.linkgather.marketing.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_group_activity")
public class GroupActivity {

    public static final int STATUS_NOT_STARTED = 0;
    public static final int STATUS_RUNNING = 1;
    public static final int STATUS_ENDED = 2;
    public static final int STATUS_STOPPED = 3;

    private Long id;
    private Long shopId;
    private Long productId;
    private Long skuId;
    private String title;
    private BigDecimal groupPrice;
    private BigDecimal originPrice;
    private Integer targetMembers;
    private Integer totalStock;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
    private Integer heat;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
