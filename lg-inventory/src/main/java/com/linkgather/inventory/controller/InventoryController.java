package com.linkgather.inventory.controller;

import com.linkgather.common.api.Result;
import com.linkgather.inventory.service.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final StockService stockService;

    @GetMapping("/activities/{activityId}/stock")
    public Result<Map<String, Object>> stock(@PathVariable Long activityId, @RequestParam Long skuId) {
        return Result.ok(Map.of("activityId", activityId, "skuId", skuId, "stock", stockService.getStock(activityId, skuId)));
    }
}
