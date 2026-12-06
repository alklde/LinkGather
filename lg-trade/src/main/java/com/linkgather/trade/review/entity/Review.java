package com.linkgather.trade.review.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_review")
public class Review {

    public static final int STATUS_HIDDEN = 0;
    public static final int STATUS_VISIBLE = 1;

    private Long id;
    private String orderNo;
    private Long userId;
    private Long shopId;
    private Long productId;
    private Long activityId;
    private Integer rating;
    private String content;
    private String images;
    private Integer anonymous;
    private String reply;
    private LocalDateTime replyTime;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
