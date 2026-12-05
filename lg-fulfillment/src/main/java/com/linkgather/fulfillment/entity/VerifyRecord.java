package com.linkgather.fulfillment.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_verify_record")
public class VerifyRecord {

    private Long id;
    private String orderNo;
    private String verifyCode;
    private Long operatorId;
    private LocalDateTime createTime;
}
