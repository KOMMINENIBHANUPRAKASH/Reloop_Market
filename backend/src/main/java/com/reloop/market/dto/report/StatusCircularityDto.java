package com.reloop.market.dto.report;

import com.reloop.market.entity.enums.ExchangeStatus;

import java.math.BigDecimal;

public record StatusCircularityDto(
    ExchangeStatus status,
    long count,
    BigDecimal agreedQuantity,
    BigDecimal verifiedQuantity
) {}
