package com.linkgather.shop.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.shop.dto.CategoryRequest;
import com.linkgather.shop.entity.Category;
import com.linkgather.shop.service.CategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public Result<List<Category>> list(@RequestParam Long shopId) {
        return Result.ok(categoryService.byShop(shopId));
    }

    @PostMapping
    public Result<Category> create(@RequestBody @Valid CategoryRequest request) {
        return Result.ok(categoryService.create(UserContext.require(), request));
    }

    @PutMapping("/{id}")
    public Result<Category> update(@PathVariable Long id, @RequestBody @Valid CategoryRequest request) {
        return Result.ok(categoryService.update(UserContext.require(), id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.disable(UserContext.require(), id);
        return Result.ok();
    }
}
