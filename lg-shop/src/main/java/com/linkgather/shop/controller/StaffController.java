package com.linkgather.shop.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.shop.dto.StaffRequest;
import com.linkgather.shop.dto.StaffVO;
import com.linkgather.shop.service.StaffService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/staff")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staffService;

    @GetMapping
    public Result<List<StaffVO>> list(@RequestParam Long shopId) {
        return Result.ok(staffService.byShop(shopId));
    }

    @PostMapping
    public Result<StaffVO> create(@RequestBody @Valid StaffRequest request) {
        return Result.ok(staffService.create(UserContext.require(), request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        staffService.disable(UserContext.require(), id);
        return Result.ok();
    }
}
