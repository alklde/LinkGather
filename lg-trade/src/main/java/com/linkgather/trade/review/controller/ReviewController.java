package com.linkgather.trade.review.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.trade.review.dto.ReviewSubmitRequest;
import com.linkgather.trade.review.dto.ReviewSummaryVO;
import com.linkgather.trade.review.dto.ReviewVO;
import com.linkgather.trade.review.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping("/orders/{orderNo}/review")
    public Result<ReviewVO> submit(@PathVariable String orderNo, @RequestBody @Valid ReviewSubmitRequest request) {
        return Result.ok(reviewService.submit(UserContext.require(), orderNo, request));
    }

    @GetMapping("/shops/{shopId}/reviews")
    public Result<ReviewSummaryVO> shopReviews(@PathVariable Long shopId,
                                               @RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "10") long size) {
        return Result.ok(reviewService.pageByShop(shopId, page, size));
    }

    @GetMapping("/products/{productId}/reviews")
    public Result<ReviewSummaryVO> productReviews(@PathVariable Long productId,
                                                  @RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "10") long size) {
        return Result.ok(reviewService.pageByProduct(productId, page, size));
    }

    @GetMapping("/reviews/mine")
    public Result<PageResult<ReviewVO>> mine(@RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10") long size) {
        return Result.ok(reviewService.mine(UserContext.require(), page, size));
    }

    @PostMapping("/reviews/{id}/reply")
    public Result<Void> reply(@PathVariable Long id, @RequestBody Map<String, String> body) {
        reviewService.reply(UserContext.require(), id, body.get("reply"));
        return Result.ok();
    }
}
