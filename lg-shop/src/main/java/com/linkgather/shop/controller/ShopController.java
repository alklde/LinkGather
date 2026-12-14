package com.linkgather.shop.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.auth.UserContext;
import com.linkgather.common.exception.BizException;
import com.linkgather.shop.dto.CreateShopRequest;
import com.linkgather.shop.dto.NearbyShopVO;
import com.linkgather.shop.dto.ShopVO;
import com.linkgather.shop.service.ShopAccessService;
import com.linkgather.shop.service.ShopService;
import com.linkgather.user.entity.Leader;
import com.linkgather.user.service.LeaderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/shops")
@RequiredArgsConstructor
public class ShopController {

    private final ShopService shopService;
    private final LeaderService leaderService;
    private final ShopAccessService shopAccessService;

    @GetMapping("/{id}")
    public Result<ShopVO> detail(@PathVariable Long id) {
        ShopVO shop = shopService.detail(id);
        if (shop == null) {
            throw new BizException(ResultCode.SHOP_NOT_FOUND);
        }
        return Result.ok(shop);
    }

    @GetMapping("/nearby")
    public Result<List<NearbyShopVO>> nearby(
            @RequestParam @DecimalMin("-180") @DecimalMax("180") double longitude,
            @RequestParam @DecimalMin("-90") @DecimalMax("90") double latitude,
            @RequestParam(defaultValue = "5") double radiusKm,
            @RequestParam(defaultValue = "10") int limit) {
        return Result.ok(shopService.nearby(longitude, latitude, radiusKm, limit));
    }


    @PostMapping("/{id}/business")
    public Result<ShopVO> business(@PathVariable Long id, @RequestParam int status) {
        Long userId = UserContext.require();
        Leader leader = leaderService.requireApproved(userId);
        shopAccessService.requireManager(userId, id);
        return Result.ok(shopService.toggleBusiness(id, status));
    }

    @GetMapping("/mine")
    public Result<List<ShopVO>> mine() {
        Leader leader = leaderService.requireApproved(UserContext.require());
        return Result.ok(shopService.listByLeader(leader.getId()));
    }

    @PostMapping
    public Result<ShopVO> create(@RequestBody @Valid CreateShopRequest request) {
        Leader leader = leaderService.requireApproved(UserContext.require());
        return Result.ok(shopService.create(leader.getId(), request));
    }
}
