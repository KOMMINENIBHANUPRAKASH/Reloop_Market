package com.reloop.market.dto.report;

import com.reloop.market.entity.enums.MaterialCategory;

import java.math.BigDecimal;

public record CategoryCircularityDto(
    MaterialCategory category,
    BigDecimal listedQuantity,
    BigDecimal requestedQuantity,
    BigDecimal reservedQuantity,
    BigDecimal verifiedExchangedQuantity,
    long submittedEventsCount,
    long approvedEventsCount,
    long verifiedEventsCount,
    long disputedEventsCount
) {}
