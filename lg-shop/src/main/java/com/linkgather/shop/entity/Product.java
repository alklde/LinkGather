package com.linkgather.shop.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_product")
public class Product {

    private Long id;
    private Long shopId;
    private String name;
    private String category;
    private Long categoryId;
    private String mainImage;
    private BigDecimal price;
    private String description;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
