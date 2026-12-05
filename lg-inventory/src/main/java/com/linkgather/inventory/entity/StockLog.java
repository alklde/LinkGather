package com.linkgather.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 库存流水：每次扣减/回滚都落一条，(order_no, type) 唯一保证幂等，同时作为对账依据。
 */
@Data
@TableName("t_stock_log")
public class StockLog {

    public static final String TYPE_DEDUCT = "DEDUCT";
    public static final String TYPE_ROLLBACK = "ROLLBACK";

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long activityId;
    private Long skuId;
    private String orderNo;
    private Integer delta;
    private String type;
    private LocalDateTime createTime;
}
