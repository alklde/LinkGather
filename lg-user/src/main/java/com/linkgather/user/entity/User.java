package com.linkgather.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_user")
public class User {

    private Long id;
    private String phone;
    private String nickname;
    private String avatar;
    private String bio;
    private String openid;
    private Integer status;
    private Integer role;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
