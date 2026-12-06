package com.linkgather.user.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.user.dto.AddressRequest;
import com.linkgather.user.dto.AddressVO;
import com.linkgather.user.entity.Address;
import com.linkgather.user.mapper.AddressMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AddressService {

    private final AddressMapper addressMapper;
    private final SnowflakeIdGenerator idGenerator;

    public List<AddressVO> list(Long userId) {
        return addressMapper.selectList(Wrappers.<Address>lambdaQuery()
                        .eq(Address::getUserId, userId)
                        .orderByDesc(Address::getIsDefault)
                        .orderByDesc(Address::getId))
                .stream().map(AddressVO::of).toList();
    }

    @Transactional
    public AddressVO create(Long userId, AddressRequest request) {
        boolean first = addressMapper.selectCount(Wrappers.<Address>lambdaQuery()
                .eq(Address::getUserId, userId)) == 0;
        boolean isDefault = first || Boolean.TRUE.equals(request.isDefault());
        if (isDefault) {
            clearDefault(userId);
        }
        Address address = new Address();
        address.setId(idGenerator.nextId());
        address.setUserId(userId);
        fill(address, request);
        address.setIsDefault(isDefault ? 1 : 0);
        addressMapper.insert(address);
        return AddressVO.of(address);
    }

    @Transactional
    public AddressVO update(Long userId, Long id, AddressRequest request) {
        Address address = require(userId, id);
        if (Boolean.TRUE.equals(request.isDefault())) {
            clearDefault(userId);
            address.setIsDefault(1);
        }
        fill(address, request);
        addressMapper.updateById(address);
        return AddressVO.of(address);
    }

    public void delete(Long userId, Long id) {
        Address address = require(userId, id);
        addressMapper.deleteById(address.getId());
    }

    private Address require(Long userId, Long id) {
        Address address = addressMapper.selectById(id);
        if (address == null || !address.getUserId().equals(userId)) {
            throw new BizException(ResultCode.ADDRESS_NOT_FOUND);
        }
        return address;
    }

    private void clearDefault(Long userId) {
        Address patch = new Address();
        patch.setIsDefault(0);
        addressMapper.update(patch, Wrappers.<Address>lambdaUpdate()
                .eq(Address::getUserId, userId)
                .eq(Address::getIsDefault, 1));
    }

    private void fill(Address address, AddressRequest request) {
        address.setReceiver(request.receiver());
        address.setPhone(request.phone());
        address.setProvince(request.province());
        address.setCity(request.city());
        address.setDistrict(request.district());
        address.setDetail(request.detail());
    }
}
