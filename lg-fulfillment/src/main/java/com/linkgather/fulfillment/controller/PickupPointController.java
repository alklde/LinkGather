package com.linkgather.fulfillment.controller;

import com.linkgather.common.api.Result;
import com.linkgather.fulfillment.dto.PickupPointVO;
import com.linkgather.fulfillment.service.PickupPointService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/pickup-points")
@RequiredArgsConstructor
public class PickupPointController {

    private final PickupPointService pickupPointService;

    @GetMapping
    public Result<List<PickupPointVO>> byShop(@RequestParam Long shopId) {
        return Result.ok(pickupPointService.byShop(shopId));
    }

    @GetMapping("/{id}")
    public Result<PickupPointVO> detail(@PathVariable Long id) {
        return Result.ok(pickupPointService.require(id));
    }
}
