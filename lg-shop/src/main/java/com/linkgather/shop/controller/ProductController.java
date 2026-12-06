package com.linkgather.shop.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.auth.UserContext;
import com.linkgather.common.exception.BizException;
import com.linkgather.shop.dto.CreateProductRequest;
import com.linkgather.shop.dto.UpdateProductRequest;
import com.linkgather.shop.dto.ProductVO;
import com.linkgather.shop.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping("/{id}")
    public Result<ProductVO> detail(@PathVariable Long id) {
        ProductVO product = productService.detail(id);
        if (product == null) {
            throw new BizException(ResultCode.PRODUCT_NOT_FOUND);
        }
        return Result.ok(product);
    }

    @GetMapping
    public Result<PageResult<ProductVO>> page(@RequestParam(required = false) Long shopId,
                                              @RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "10") long size) {
        return Result.ok(productService.page(shopId, page, Math.min(size, 50)));
    }


    @GetMapping("/manage")
    public Result<PageResult<ProductVO>> manage(@RequestParam(required = false) Long shopId,
                                                @RequestParam(required = false) Integer status,
                                                @RequestParam(defaultValue = "1") long page,
                                                @RequestParam(defaultValue = "10") long size) {
        return Result.ok(productService.managePage(shopId, status, page, size));
    }

    @PutMapping("/{id}")
    public Result<ProductVO> update(@PathVariable Long id, @RequestBody @Valid UpdateProductRequest request) {
        return Result.ok(productService.update(UserContext.require(), id, request));
    }

    @PostMapping("/{id}/status")
    public Result<ProductVO> toggle(@PathVariable Long id, @RequestParam int status) {
        return Result.ok(productService.toggle(UserContext.require(), id, status));
    }

    @PostMapping
    public Result<ProductVO> create(@RequestBody @Valid CreateProductRequest request) {
        return Result.ok(productService.create(UserContext.require(), request));
    }
}
