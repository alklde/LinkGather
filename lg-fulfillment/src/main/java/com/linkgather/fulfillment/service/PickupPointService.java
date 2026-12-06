package com.linkgather.fulfillment.service;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.fulfillment.dto.PickupPointRequest;
import com.linkgather.fulfillment.dto.PickupPointVO;
import com.linkgather.fulfillment.entity.PickupPoint;
import com.linkgather.fulfillment.mapper.PickupPointMapper;
import com.linkgather.shop.service.ShopAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PickupPointService {

    private final PickupPointMapper pickupPointMapper;
    private final ShopAccessService shopAccess;
    private final SnowflakeIdGenerator idGenerator;

    public List<PickupPointVO> byShop(Long shopId) {
        return pickupPointMapper.selectByShopId(shopId).stream().map(PickupPointVO::of).toList();
    }

    public PickupPointVO require(Long id) {
        PickupPoint point = pickupPointMapper.selectById(id);
        if (point == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "自提点不存在");
        }
        return PickupPointVO.of(point);
    }

    @Transactional
    public PickupPointVO create(Long operatorId, PickupPointRequest request) {
        shopAccess.requireManager(operatorId, request.shopId());
        PickupPoint point = new PickupPoint();
        point.setId(idGenerator.nextId());
        point.setShopId(request.shopId());
        point.setName(request.name());
        point.setAddress(request.address());
        point.setLongitude(request.longitude());
        point.setLatitude(request.latitude());
        point.setStatus(1);
        pickupPointMapper.insert(point);
        return PickupPointVO.of(point);
    }

    @Transactional
    public PickupPointVO update(Long operatorId, Long id, PickupPointRequest request) {
        PickupPoint point = pickupPointMapper.selectById(id);
        if (point == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "自提点不存在");
        }
        shopAccess.requireManager(operatorId, point.getShopId());
        point.setName(request.name());
        point.setAddress(request.address());
        point.setLongitude(request.longitude());
        point.setLatitude(request.latitude());
        pickupPointMapper.updateById(point);
        return PickupPointVO.of(point);
    }

    @Transactional
    public void disable(Long operatorId, Long id) {
        PickupPoint point = pickupPointMapper.selectById(id);
        if (point == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "自提点不存在");
        }
        shopAccess.requireManager(operatorId, point.getShopId());
        point.setStatus(0);
        pickupPointMapper.updateById(point);
    }

}
