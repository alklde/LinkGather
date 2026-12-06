package com.linkgather.community.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_follow")
public class Follow {
    private Long id;
    private Long userId;
    private Long followUserId;
    private LocalDateTime createTime;
}
