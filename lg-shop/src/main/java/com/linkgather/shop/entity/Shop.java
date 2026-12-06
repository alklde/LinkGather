package com.linkgather.shop.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_shop")
public class Shop {

    private Long id;
    private Long leaderId;
    private String name;
    private String logo;
    private String address;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private Integer status;
    /** 0 休息中 1 营业中。 */
    private Integer businessStatus;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
