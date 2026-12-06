package com.linkgather.shop.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_staff")
public class Staff {

    public static final int ROLE_MANAGER = 1;
    public static final int ROLE_VERIFIER = 2;

    private Long id;
    private Long userId;
    private Long shopId;
    private String name;
    private Integer role;
    private Integer status;
    private LocalDateTime createTime;
}
