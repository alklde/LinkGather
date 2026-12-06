package com.linkgather.shop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProductRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 50) String category,
        Long categoryId,
        @Size(max = 500) String description,
        String mainImage) {
}
