package com.linkgather.shop.service;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.shop.dto.CategoryRequest;
import com.linkgather.shop.entity.Category;
import com.linkgather.shop.mapper.CategoryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryMapper categoryMapper;
    private final ShopAccessService shopAccess;
    private final SnowflakeIdGenerator idGenerator;

    public List<Category> byShop(Long shopId) {
        return categoryMapper.selectByShop(shopId);
    }

    @Transactional
    public Category create(Long operatorId, CategoryRequest request) {
        if (request.shopId() == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "shopId 不能为空");
        }
        shopAccess.requireManager(operatorId, request.shopId());
        Category category = new Category();
        category.setId(idGenerator.nextId());
        category.setShopId(request.shopId());
        category.setName(request.name());
        category.setSort(request.sort() == null ? 0 : request.sort());
        category.setStatus(1);
        categoryMapper.insert(category);
        return category;
    }

    @Transactional
    public Category update(Long operatorId, Long id, CategoryRequest request) {
        Category category = require(id);
        shopAccess.requireManager(operatorId, category.getShopId());
        category.setName(request.name());
        if (request.sort() != null) {
            category.setSort(request.sort());
        }
        categoryMapper.updateById(category);
        return category;
    }

    @Transactional
    public void disable(Long operatorId, Long id) {
        Category category = require(id);
        shopAccess.requireManager(operatorId, category.getShopId());
        category.setStatus(0);
        categoryMapper.updateById(category);
    }

    public Category require(Long id) {
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BizException(ResultCode.CATEGORY_NOT_FOUND);
        }
        return category;
    }

}
