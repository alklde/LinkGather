package com.linkgather.shop.dto;

import com.linkgather.shop.entity.Staff;

public record StaffVO(Long id, Long shopId, Long userId, String name, Integer role, String roleText,
                      Integer status, String phone) {

    public static StaffVO of(Staff staff, String phone) {
        return new StaffVO(staff.getId(), staff.getShopId(), staff.getUserId(), staff.getName(),
                staff.getRole(), staff.getRole() == Staff.ROLE_MANAGER ? "店长" : "核销员",
                staff.getStatus(), phone);
    }
}
