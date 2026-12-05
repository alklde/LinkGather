package com.linkgather.fulfillment.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_pickup_point")
public class PickupPoint {

    public static final int STATUS_ENABLED = 1;

    private Long id;
    private Long shopId;
    private String name;
    private String address;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private Integer status;
    private LocalDateTime createTime;
}
