package com.linkgather.trade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 购物车条目：一个用户对同一个活动只保留一条记录（uk_user_activity），
 * 重复加入时累加数量，避免同一活动在购物车里出现多行。
 */
@Data
@TableName("t_cart_item")
public class CartItem {

    public static final int CHECKED = 1;
    public static final int UNCHECKED = 0;

    private Long id;
    private Long userId;
    private Long activityId;
    private Integer quantity;
    private Integer checked;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
