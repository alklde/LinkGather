package com.linkgather.trade.review.dto;

import com.linkgather.common.api.PageResult;

import java.math.BigDecimal;

public record ReviewSummaryVO(BigDecimal avgRating, long count, PageResult<ReviewVO> page) {
}
