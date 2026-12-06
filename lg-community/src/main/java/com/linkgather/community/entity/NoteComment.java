package com.linkgather.community.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_note_comment")
public class NoteComment {
    private Long id;
    private Long noteId;
    private Long userId;
    private String content;
    private LocalDateTime createTime;
}
