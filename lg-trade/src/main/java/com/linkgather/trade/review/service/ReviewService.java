package com.linkgather.trade.review.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.marketing.dto.ActivityDetailVO;
import com.linkgather.marketing.service.ActivityService;
import com.linkgather.shop.entity.Shop;
import com.linkgather.shop.mapper.ShopMapper;
import com.linkgather.trade.entity.Order;
import com.linkgather.trade.mapper.OrderMapper;
import com.linkgather.trade.review.dto.ReviewSubmitRequest;
import com.linkgather.trade.review.dto.ReviewSummaryVO;
import com.linkgather.trade.review.dto.ReviewVO;
import com.linkgather.trade.review.entity.Review;
import com.linkgather.trade.review.mapper.ReviewMapper;
import com.linkgather.user.entity.Leader;
import com.linkgather.user.entity.User;
import com.linkgather.user.mapper.UserMapper;
import com.linkgather.user.service.LeaderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewMapper reviewMapper;
    private final OrderMapper orderMapper;
    private final UserMapper userMapper;
    private final ShopMapper shopMapper;
    private final ActivityService activityService;
    private final LeaderService leaderService;
    private final SnowflakeIdGenerator idGenerator;

    @Transactional
    public ReviewVO submit(Long userId, String orderNo, ReviewSubmitRequest request) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND);
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.FORBIDDEN);
        }
        if (order.getStatus() != Order.STATUS_VERIFIED) {
            throw new BizException(ResultCode.ORDER_STATUS_ILLEGAL, "只有已核销的订单可以评价");
        }
        Long exists = reviewMapper.selectCount(new LambdaQueryWrapper<Review>().eq(Review::getOrderNo, orderNo));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.REVIEW_DUPLICATE);
        }
        ActivityDetailVO detail = activityService.detail(order.getActivityId());
        if (detail == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        Review review = new Review();
        review.setId(idGenerator.nextId());
        review.setOrderNo(orderNo);
        review.setUserId(userId);
        review.setShopId(detail.activity().shopId());
        review.setProductId(detail.activity().productId());
        review.setActivityId(order.getActivityId());
        review.setRating(request.rating());
        review.setContent(request.content());
        review.setImages(request.images() == null || request.images().isEmpty() ? null : String.join(",", request.images()));
        review.setAnonymous(Boolean.TRUE.equals(request.anonymous()) ? 1 : 0);
        review.setStatus(Review.STATUS_VISIBLE);
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.REVIEW_DUPLICATE);
        }
        log.info("评价提交 orderNo={}, shopId={}, rating={}", orderNo, review.getShopId(), review.getRating());
        return ReviewVO.of(review, nicknameOf(userId, review.getAnonymous() == 1));
    }

    public ReviewSummaryVO pageByShop(Long shopId, long page, long size) {
        IPage<Review> p = reviewMapper.pageByShop(new Page<>(page, size), shopId);
        return summary(p, reviewMapper.avgByShop(shopId), reviewMapper.countVisibleByShop(shopId));
    }

    public ReviewSummaryVO pageByProduct(Long productId, long page, long size) {
        IPage<Review> p = reviewMapper.pageByProduct(new Page<>(page, size), productId);
        return summary(p, reviewMapper.avgByProduct(productId), reviewMapper.countVisibleByProduct(productId));
    }

    public PageResult<ReviewVO> mine(Long userId, long page, long size) {
        IPage<Review> p = reviewMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Review>().eq(Review::getUserId, userId).orderByDesc(Review::getCreateTime));
        return toPage(p);
    }

    public PageResult<ReviewVO> adminPage(Integer status, long page, long size) {
        LambdaQueryWrapper<Review> wrapper = new LambdaQueryWrapper<Review>().orderByDesc(Review::getCreateTime);
        if (status != null) {
            wrapper.eq(Review::getStatus, status);
        }
        return toPage(reviewMapper.selectPage(new Page<>(page, size), wrapper));
    }

    @Transactional
    public void reply(Long operatorId, Long reviewId, String reply) {
        Review review = requireReview(reviewId);
        Shop shop = shopMapper.selectById(review.getShopId());
        User user = userMapper.selectById(operatorId);
        boolean admin = user != null && user.getRole() != null && user.getRole() == 1;
        boolean owner = false;
        if (!admin && shop != null) {
            Leader leader = leaderService.requireApproved(operatorId);
            owner = leader.getId().equals(shop.getLeaderId());
        }
        if (!admin && !owner) {
            throw new BizException(ResultCode.FORBIDDEN, "只有店铺团长或平台管理员可以回复评价");
        }
        review.setReply(reply);
        review.setReplyTime(LocalDateTime.now());
        reviewMapper.updateById(review);
    }

    @Transactional
    public void setStatus(Long reviewId, int status) {
        Review review = requireReview(reviewId);
        review.setStatus(status);
        reviewMapper.updateById(review);
    }

    private Review requireReview(Long reviewId) {
        Review review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BizException(ResultCode.REVIEW_NOT_FOUND);
        }
        return review;
    }

    private ReviewSummaryVO summary(IPage<Review> p, BigDecimal avg, long count) {
        return new ReviewSummaryVO(round(avg), count, toPage(p));
    }

    private PageResult<ReviewVO> toPage(IPage<Review> p) {
        Map<Long, User> users = loadUsers(p.getRecords());
        List<ReviewVO> records = p.getRecords().stream()
                .map(r -> ReviewVO.of(r, nicknameOf(users.get(r.getUserId()), r.getAnonymous() == 1)))
                .toList();
        return new PageResult<>(p.getTotal(), p.getCurrent(), p.getSize(), records);
    }

    private Map<Long, User> loadUsers(List<Review> reviews) {
        List<Long> ids = reviews.stream().map(Review::getUserId).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(ids).stream().collect(Collectors.toMap(User::getId, Function.identity()));
    }

    private String nicknameOf(Long userId, boolean anonymous) {
        if (anonymous) {
            return "匿名用户";
        }
        return nicknameOf(userMapper.selectById(userId), false);
    }

    private String nicknameOf(User user, boolean anonymous) {
        if (anonymous || user == null) {
            return anonymous ? "匿名用户" : "邻居";
        }
        String nickname = user.getNickname();
        if (nickname != null && !nickname.isBlank()) {
            return nickname;
        }
        String phone = user.getPhone();
        return phone != null && phone.length() == 11 ? phone.substring(0, 3) + "****" + phone.substring(7) : "邻居";
    }

    private BigDecimal round(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return value.setScale(1, RoundingMode.HALF_UP);
    }
}
