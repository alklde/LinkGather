package com.linkgather.shop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CategoryRequest(Long shopId, @NotBlank @Size(max = 50) String name, Integer sort) {
}
