package com.linkgather.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(@NotBlank @Size(max = 50) String receiver,
                             @NotBlank @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确") String phone,
                             @Size(max = 50) String province,
                             @Size(max = 50) String city,
                             @Size(max = 50) String district,
                             @NotBlank @Size(max = 200) String detail,
                             Boolean isDefault) {
}
