package com.linkgather.trade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_group_instance")
public class GroupInstance {

    public static final int STATUS_JOINING = 0;
    public static final int STATUS_SUCCESS = 1;
    public static final int STATUS_DISSOLVED = 2;

    private Long id;
    private Long activityId;
    private Integer targetMembers;
    private Integer memberCount;
    private Integer status;
    private LocalDateTime deadline;
    private LocalDateTime successTime;
    private LocalDateTime dissolveTime;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
