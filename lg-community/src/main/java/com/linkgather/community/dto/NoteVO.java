package com.linkgather.community.dto;

import com.linkgather.community.entity.Note;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

public record NoteVO(Long id, Long userId, String title, String content, List<String> images,
                     String authorName, String authorAvatar, Long shopId, Long activityId,
                     Integer likeCount, Integer favoriteCount, Integer commentCount, Integer viewCount,
                     Boolean liked, Boolean favorited, LocalDateTime createTime) {

    public static List<String> split(String images) {
        if (images == null || images.isBlank()) {
            return List.of();
        }
        return Arrays.stream(images.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public static NoteVO of(Note n, String name, String avatar, boolean liked, boolean favorited) {
        return new NoteVO(n.getId(), n.getUserId(), n.getTitle(), n.getContent(), split(n.getImages()),
                name, avatar, n.getShopId(), n.getActivityId(), n.getLikeCount(), n.getFavoriteCount(),
                n.getCommentCount(), n.getViewCount(), liked, favorited, n.getCreateTime());
    }
}
