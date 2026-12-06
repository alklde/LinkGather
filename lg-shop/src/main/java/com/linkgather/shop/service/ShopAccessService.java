package com.linkgather.shop.service;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.shop.entity.Shop;
import com.linkgather.user.entity.Leader;
import com.linkgather.user.entity.User;
import com.linkgather.user.mapper.UserMapper;
import com.linkgather.user.service.LeaderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 店铺管理权限：平台管理员可以管理任意店铺，团长只能管理自己的店铺。 */
@Service
@RequiredArgsConstructor
public class ShopAccessService {

    private final ShopService shopService;
    private final UserMapper userMapper;
    private final LeaderService leaderService;

    public Shop requireManager(Long userId, Long shopId) {
        Shop shop = shopService.requireShop(shopId);
        User user = userMapper.selectById(userId);
        if (user != null && user.getRole() != null && user.getRole() == 1) {
            return shop;
        }
        Leader leader = leaderService.findByUserId(userId);
        if (leader != null && leader.getStatus() == Leader.STATUS_APPROVED
                && leader.getId().equals(shop.getLeaderId())) {
            return shop;
        }
        throw new BizException(ResultCode.FORBIDDEN, "只能管理自己店铺的数据");
    }
}
