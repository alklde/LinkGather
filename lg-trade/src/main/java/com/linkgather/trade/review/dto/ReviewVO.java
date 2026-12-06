package com.linkgather.trade.review.dto;

import com.linkgather.trade.review.entity.Review;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

public record ReviewVO(Long id, String orderNo, Long shopId, Long productId, Long activityId,
                       String userNickname, Integer rating, String content, List<String> images,
                       Boolean anonymous, String reply, LocalDateTime replyTime,
                       Integer status, LocalDateTime createTime) {

    public static ReviewVO of(Review review, String nickname) {
        List<String> images = review.getImages() == null || review.getImages().isBlank()
                ? List.of()
                : Arrays.stream(review.getImages().split(",")).filter(s -> !s.isBlank()).toList();
        return new ReviewVO(review.getId(), review.getOrderNo(), review.getShopId(), review.getProductId(),
                review.getActivityId(), nickname, review.getRating(), review.getContent(), images,
                review.getAnonymous() != null && review.getAnonymous() == 1,
                review.getReply(), review.getReplyTime(), review.getStatus(), review.getCreateTime());
    }
}
