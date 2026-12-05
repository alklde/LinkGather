package com.linkgather.shop.cache;

import com.linkgather.common.cache.BloomSource;
import com.linkgather.shop.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ProductBloomSource implements BloomSource {

    private final ProductMapper productMapper;

    @Override
    public String name() {
        return "product";
    }

    @Override
    public List<String> keys() {
        return productMapper.selectAllIds().stream().map(String::valueOf).toList();
    }
}
