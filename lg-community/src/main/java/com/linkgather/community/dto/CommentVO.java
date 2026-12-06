package com.linkgather.community.dto;

import com.linkgather.community.entity.NoteComment;

import java.time.LocalDateTime;

public record CommentVO(Long id, Long userId, String nickname, String avatar, String content,
                        LocalDateTime createTime) {

    public static CommentVO of(NoteComment c, String nickname, String avatar) {
        return new CommentVO(c.getId(), c.getUserId(), nickname, avatar, c.getContent(), c.getCreateTime());
    }
}
