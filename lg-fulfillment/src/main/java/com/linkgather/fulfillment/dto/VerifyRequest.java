package com.linkgather.fulfillment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyRequest(@NotBlank @Pattern(regexp = "\\d{6}", message = "核销码为 6 位数字") String code) {
}
