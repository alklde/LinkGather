package com.linkgather.marketing.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.marketing.dto.CouponRequest;
import com.linkgather.marketing.dto.CouponVO;
import com.linkgather.marketing.dto.UserCouponVO;
import com.linkgather.marketing.service.CouponService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    @GetMapping
    public Result<List<CouponVO>> list(@RequestParam(required = false) Long shopId) {
        return Result.ok(couponService.listByShop(UserContext.require(), shopId));
    }

    @PostMapping
    public Result<CouponVO> create(@RequestBody @Valid CouponRequest request) {
        return Result.ok(CouponVO.of(couponService.create(UserContext.require(), request), false));
    }

    @PostMapping("/{id}/claim")
    public Result<UserCouponVO> claim(@PathVariable Long id) {
        return Result.ok(couponService.vo(couponService.claim(UserContext.require(), id)));
    }

    @GetMapping("/mine")
    public Result<List<UserCouponVO>> mine(@RequestParam(required = false) Integer status) {
        return Result.ok(couponService.mine(UserContext.require(), status));
    }

    @GetMapping("/available")
    public Result<List<UserCouponVO>> available(@RequestParam Long shopId,
                                                @RequestParam BigDecimal amount) {
        return Result.ok(couponService.available(UserContext.require(), shopId, amount));
    }
}
