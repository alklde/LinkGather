package com.linkgather.shop.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.shop.dto.StaffRequest;
import com.linkgather.shop.dto.StaffVO;
import com.linkgather.shop.entity.Staff;
import com.linkgather.shop.mapper.StaffMapper;
import com.linkgather.user.entity.User;
import com.linkgather.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StaffService {

    private final StaffMapper staffMapper;
    private final UserMapper userMapper;
    private final ShopAccessService shopAccess;
    private final SnowflakeIdGenerator idGenerator;

    public List<StaffVO> byShop(Long shopId) {
        List<Staff> staffs = staffMapper.selectList(Wrappers.<Staff>lambdaQuery()
                .eq(Staff::getShopId, shopId).eq(Staff::getStatus, 1).orderByAsc(Staff::getId));
        List<Long> userIds = staffs.stream().map(Staff::getUserId).toList();
        Map<Long, User> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream().collect(Collectors.toMap(User::getId, Function.identity()));
        return staffs.stream().map(s -> {
            User user = users.get(s.getUserId());
            return StaffVO.of(s, user == null ? null : user.getPhone());
        }).toList();
    }

    @Transactional
    public StaffVO create(Long operatorId, StaffRequest request) {
        shopAccess.requireManager(operatorId, request.shopId());
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getPhone, request.phone()));
        if (user == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "该手机号尚未注册，请先让员工登录一次");
        }
        Staff existing = staffMapper.selectOne(Wrappers.<Staff>lambdaQuery()
                .eq(Staff::getUserId, user.getId()));
        if (existing != null) {
            throw new BizException(ResultCode.PARAM_INVALID, "该用户已经是本店员工");
        }
        Staff staff = new Staff();
        staff.setId(idGenerator.nextId());
        staff.setUserId(user.getId());
        staff.setShopId(request.shopId());
        staff.setName(request.name());
        staff.setRole(request.role());
        staff.setStatus(1);
        staffMapper.insert(staff);
        return StaffVO.of(staff, user.getPhone());
    }

    @Transactional
    public void disable(Long operatorId, Long id) {
        Staff staff = staffMapper.selectById(id);
        if (staff == null) {
            throw new BizException(ResultCode.STAFF_NOT_FOUND);
        }
        shopAccess.requireManager(operatorId, staff.getShopId());
        staff.setStatus(0);
        staffMapper.updateById(staff);
    }

    public boolean isStaffOf(Long userId, Long shopId) {
        Staff staff = staffMapper.selectOne(Wrappers.<Staff>lambdaQuery()
                .eq(Staff::getUserId, userId).eq(Staff::getShopId, shopId).eq(Staff::getStatus, 1));
        return staff != null;
    }

}
