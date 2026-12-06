package com.linkgather.shop.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.cache.BloomService;
import com.linkgather.common.cache.MultiLevelCache;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.shop.dto.CreateProductRequest;
import com.linkgather.shop.dto.ProductVO;
import com.linkgather.shop.dto.SkuItem;
import com.linkgather.shop.dto.SkuVO;
import com.linkgather.shop.dto.UpdateProductRequest;
import com.linkgather.shop.entity.Category;
import com.linkgather.shop.entity.Product;
import com.linkgather.shop.entity.Shop;
import com.linkgather.shop.entity.Sku;
import com.linkgather.shop.mapper.CategoryMapper;
import com.linkgather.shop.mapper.ProductMapper;
import com.linkgather.shop.mapper.SkuMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private static final String BLOOM_NAME = "product";
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);

    private final ProductMapper productMapper;
    private final SkuMapper skuMapper;
    private final CategoryMapper categoryMapper;
    private final ShopService shopService;
    private final ShopAccessService shopAccess;
    private final MultiLevelCache cache;
    private final BloomService bloomService;
    private final SnowflakeIdGenerator idGenerator;

    public ProductVO detail(Long id) {
        if (!bloomService.mightContain(BLOOM_NAME, id)) {
            return null;
        }
        return cache.get("lg:cache:product:" + id, ProductVO.class, () -> load(id), CACHE_TTL);
    }

    private ProductVO load(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            return null;
        }
        List<SkuVO> skus = skuMapper.selectByProductId(id).stream().map(SkuVO::of).toList();
        return ProductVO.of(product, skus);
    }

    public PageResult<ProductVO> page(Long shopId, long pageNo, long pageSize) {
        Page<Product> page = productMapper.selectPage(Page.of(pageNo, pageSize),
                Wrappers.<Product>lambdaQuery()
                        .eq(shopId != null, Product::getShopId, shopId)
                        .eq(Product::getStatus, 1)
                        .orderByDesc(Product::getId));
        List<ProductVO> records = new ArrayList<>(page.getRecords().size());
        for (Product product : page.getRecords()) {
            records.add(ProductVO.of(product, skuMapper.selectByProductId(product.getId())
                    .stream().map(SkuVO::of).toList()));
        }
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }

    @Transactional
    public ProductVO create(Long operatorId, CreateProductRequest request) {
        Shop shop = shopAccess.requireManager(operatorId, request.shopId());
        Product product = new Product();
        product.setId(idGenerator.nextId());
        product.setShopId(shop.getId());
        product.setName(request.name());
        product.setCategory(request.category());
        product.setCategoryId(request.categoryId());
        product.setMainImage(request.mainImage());
        product.setDescription(request.description());
        product.setPrice(request.skus().stream().map(SkuItem::price).min(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO));
        product.setStatus(1);
        productMapper.insert(product);

        for (SkuItem item : request.skus()) {
            Sku sku = new Sku();
            sku.setId(idGenerator.nextId());
            sku.setProductId(product.getId());
            sku.setName(item.name());
            sku.setPrice(item.price());
            sku.setStatus(1);
            skuMapper.insert(sku);
        }
        bloomService.put(BLOOM_NAME, product.getId());
        return detail(product.getId());
    }


    @Transactional
    public ProductVO update(Long operatorId, Long id, UpdateProductRequest request) {
        Product product = requireProduct(id);
        shopAccess.requireManager(operatorId, product.getShopId());
        product.setName(request.name());
        if (request.categoryId() != null) {
            Category category = categoryMapper.selectById(request.categoryId());
            if (category == null) {
                throw new BizException(ResultCode.CATEGORY_NOT_FOUND);
            }
            product.setCategoryId(category.getId());
            product.setCategory(category.getName());
        } else if (request.category() != null) {
            product.setCategory(request.category());
        }
        if (request.description() != null) {
            product.setDescription(request.description());
        }
        if (request.mainImage() != null) {
            product.setMainImage(request.mainImage());
        }
        productMapper.updateById(product);
        cache.evict("lg:cache:product:" + id);
        return detail(id);
    }

    @Transactional
    public ProductVO toggle(Long operatorId, Long id, int status) {
        Product product = requireProduct(id);
        shopAccess.requireManager(operatorId, product.getShopId());
        product.setStatus(status == 1 ? 1 : 0);
        productMapper.updateById(product);
        cache.evict("lg:cache:product:" + id);
        return detail(id);
    }

    /** 商家后台：包含下架商品。 */
    public PageResult<ProductVO> managePage(Long shopId, Integer status, long pageNo, long pageSize) {
        Page<Product> page = productMapper.selectPage(Page.of(pageNo, pageSize),
                Wrappers.<Product>lambdaQuery()
                        .eq(shopId != null, Product::getShopId, shopId)
                        .eq(status != null, Product::getStatus, status)
                        .orderByDesc(Product::getId));
        List<ProductVO> records = page.getRecords().stream()
                .map(product -> ProductVO.of(product, skuMapper.selectByProductId(product.getId())
                        .stream().map(SkuVO::of).toList()))
                .toList();
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }


    public Product requireProduct(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(ResultCode.PRODUCT_NOT_FOUND);
        }
        return product;
    }

    public Sku requireSku(Long skuId) {
        Sku sku = skuMapper.selectOneById(skuId);
        if (sku == null) {
            throw new BizException(ResultCode.PRODUCT_NOT_FOUND);
        }
        return sku;
    }
}
