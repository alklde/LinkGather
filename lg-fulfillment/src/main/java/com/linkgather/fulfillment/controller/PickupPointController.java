package com.linkgather.fulfillment.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.fulfillment.dto.PickupPointRequest;
import com.linkgather.fulfillment.dto.PickupPointVO;
import com.linkgather.fulfillment.service.PickupPointService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;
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

    @PostMapping
    public Result<PickupPointVO> create(@RequestBody @Valid PickupPointRequest request) {
        return Result.ok(pickupPointService.create(UserContext.require(), request));
    }

    @PutMapping("/{id}")
    public Result<PickupPointVO> update(@PathVariable Long id, @RequestBody @Valid PickupPointRequest request) {
        return Result.ok(pickupPointService.update(UserContext.require(), id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        pickupPointService.disable(UserContext.require(), id);
        return Result.ok();
    }

    @GetMapping("/{id}")
    public Result<PickupPointVO> detail(@PathVariable Long id) {
        return Result.ok(pickupPointService.require(id));
    }
}
