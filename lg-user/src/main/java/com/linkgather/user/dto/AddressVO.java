package com.linkgather.user.dto;

import com.linkgather.user.entity.Address;

public record AddressVO(Long id, String receiver, String phone, String province, String city,
                        String district, String detail, Boolean isDefault) {

    public static AddressVO of(Address a) {
        return new AddressVO(a.getId(), a.getReceiver(), a.getPhone(), a.getProvince(), a.getCity(),
                a.getDistrict(), a.getDetail(), a.getIsDefault() != null && a.getIsDefault() == 1);
    }
}
