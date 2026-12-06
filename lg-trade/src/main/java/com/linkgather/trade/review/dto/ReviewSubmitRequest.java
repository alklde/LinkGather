package com.linkgather.trade.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ReviewSubmitRequest(
        @NotNull @Min(1) @Max(5) Integer rating,
        @Size(max = 500) String content,
        @Size(max = 6) List<@Size(max = 200) String> images,
        Boolean anonymous) {
}
