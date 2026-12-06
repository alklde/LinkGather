package com.linkgather.user.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.user.dto.AddressRequest;
import com.linkgather.user.dto.AddressVO;
import com.linkgather.user.service.AddressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public Result<List<AddressVO>> list() {
        return Result.ok(addressService.list(UserContext.require()));
    }

    @PostMapping
    public Result<AddressVO> create(@RequestBody @Valid AddressRequest request) {
        return Result.ok(addressService.create(UserContext.require(), request));
    }

    @PutMapping("/{id}")
    public Result<AddressVO> update(@PathVariable Long id, @RequestBody @Valid AddressRequest request) {
        return Result.ok(addressService.update(UserContext.require(), id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        addressService.delete(UserContext.require(), id);
        return Result.ok();
    }
}
