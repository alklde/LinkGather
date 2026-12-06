package com.linkgather.user.dto;

import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(@Size(max = 50) String nickname,
                                   @Size(max = 255) String avatar,
                                   @Size(max = 200) String bio) {
}
