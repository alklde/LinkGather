package com.linkgather.shop.cache;

import com.linkgather.common.cache.BloomSource;
import com.linkgather.shop.mapper.ShopMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ShopBloomSource implements BloomSource {

    private final ShopMapper shopMapper;

    @Override
    public String name() {
        return "shop";
    }

    @Override
    public List<String> keys() {
        return shopMapper.selectAllIds().stream().map(String::valueOf).toList();
    }
}
