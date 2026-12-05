package com.linkgather.fulfillment.service;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.fulfillment.dto.PickupPointVO;
import com.linkgather.fulfillment.mapper.PickupPointMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PickupPointService {

    private final PickupPointMapper pickupPointMapper;

    public List<PickupPointVO> byShop(Long shopId) {
        return pickupPointMapper.selectByShopId(shopId).stream().map(PickupPointVO::of).toList();
    }

    public PickupPointVO require(Long id) {
        var point = pickupPointMapper.selectById(id);
        if (point == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "自提点不存在");
        }
        return PickupPointVO.of(point);
    }
}
