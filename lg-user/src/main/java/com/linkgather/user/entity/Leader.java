package com.linkgather.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_leader")
public class Leader {

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_APPROVED = 1;
    public static final int STATUS_REJECTED = 2;

    private Long id;
    private Long userId;
    private String realName;
    private String phone;
    private BigDecimal commissionRate;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
