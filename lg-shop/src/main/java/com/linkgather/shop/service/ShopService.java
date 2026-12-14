package com.linkgather.shop.service;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.cache.BloomService;
import com.linkgather.common.cache.MultiLevelCache;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.shop.dto.CreateShopRequest;
import com.linkgather.shop.dto.NearbyShopVO;
import com.linkgather.shop.dto.ShopVO;
import com.linkgather.shop.entity.Shop;
import com.linkgather.shop.mapper.ShopMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Metrics;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.domain.geo.GeoReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShopService {

    private static final String GEO_KEY = "lg:geo:shop";
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);
    private static final String BLOOM_NAME = "shop";

    private final ShopMapper shopMapper;
    private final MultiLevelCache cache;
    private final BloomService bloomService;
    private final StringRedisTemplate redisTemplate;
    private final SnowflakeIdGenerator idGenerator;

    /** 布隆过滤器先挡一层，缓存再挡一层，都没有才回源（经典的"穿透三件套"）。 */
    public ShopVO detail(Long id) {
        if (!bloomService.mightContain(BLOOM_NAME, id)) {
            return null;
        }
        return cache.get("lg:cache:shop:" + id, ShopVO.class, () -> {
            Shop shop = shopMapper.selectById(id);
            return shop == null ? null : ShopVO.of(shop);
        }, CACHE_TTL);
    }


    /** 商家切换营业状态：0 休息中，1 营业中。 */
    @Transactional
    public ShopVO toggleBusiness(Long shopId, int status) {
        Shop shop = requireShop(shopId);
        shop.setBusinessStatus(status == 1 ? 1 : 0);
        shopMapper.updateById(shop);
        cache.evict("lg:cache:shop:" + shopId);
        return ShopVO.of(shop);
    }

    public Shop requireShop(Long id) {
        ShopVO vo = detail(id);
        if (vo == null) {
            throw new BizException(ResultCode.SHOP_NOT_FOUND);
        }
        return shopMapper.selectById(id);
    }

    @Transactional
    public ShopVO create(Long leaderId, CreateShopRequest request) {
        Shop shop = new Shop();
        shop.setId(idGenerator.nextId());
        shop.setLeaderId(leaderId);
        shop.setName(request.name());
        shop.setLogo(request.logo());
        shop.setAddress(request.address());
        shop.setLongitude(request.longitude());
        shop.setLatitude(request.latitude());
        shop.setStatus(1);
        shop.setBusinessStatus(1);
        shopMapper.insert(shop);

        redisTemplate.opsForGeo().add(GEO_KEY,
                new org.springframework.data.geo.Point(request.longitude().doubleValue(), request.latitude().doubleValue()),
                String.valueOf(shop.getId()));
        bloomService.put(BLOOM_NAME, shop.getId());
        log.info("店铺创建完成 shopId={}, leaderId={}", shop.getId(), leaderId);
        return ShopVO.of(shop);
    }

    /** 团长自己的店铺列表。 */
    public List<ShopVO> listByLeader(Long leaderId) {
        return shopMapper.selectByLeaderId(leaderId).stream().map(ShopVO::of).toList();
    }

    /** 就近店铺：Redis GEO 排序，避免 MySQL 全表算距离。 */
    public List<NearbyShopVO> nearby(double longitude, double latitude, double radiusKm, int limit) {
        GeoResults<RedisGeoCommands.GeoLocation<String>> results = redisTemplate.opsForGeo().search(
                GEO_KEY,
                GeoReference.fromCoordinate(longitude, latitude),
                new Distance(radiusKm, Metrics.KILOMETERS),
                RedisGeoCommands.GeoSearchCommandArgs.newGeoSearchArgs().includeDistance().sortAscending().limit(limit));
        List<NearbyShopVO> shops = new ArrayList<>();
        if (results == null) {
            return shops;
        }
        for (GeoResult<RedisGeoCommands.GeoLocation<String>> result : results) {
            Long shopId = Long.valueOf(result.getContent().getName());
            ShopVO shop = detail(shopId);
            if (shop != null) {
                shops.add(new NearbyShopVO(shop, result.getDistance().getValue()));
            }
        }
        return shops;
    }
}
