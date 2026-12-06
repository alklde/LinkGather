package com.linkgather.user.dto;

import com.linkgather.user.entity.User;

public record UserVO(Long id, String phone, String nickname, String avatar, String bio, Integer role) {

    public static UserVO of(User user) {
        return new UserVO(user.getId(), mask(user.getPhone()), user.getNickname(), user.getAvatar(), user.getBio(),
                user.getRole());
    }

    private static String mask(String phone) {
        if (phone == null || phone.length() < 11) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }
}
