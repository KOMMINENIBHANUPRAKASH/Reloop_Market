package com.reloop.market.dto.report;

import java.math.BigDecimal;

public record CircularitySummaryDto(
    BigDecimal listedQuantity,
    BigDecimal availableQuantity,
    BigDecimal requestedQuantity,
    BigDecimal reservedQuantity,
    BigDecimal verifiedExchangedQuantity,
    long listingsCount,
    long submittedEventsCount,
    long approvedEventsCount,
    long verifiedEventsCount,
    long disputedEventsCount
) {}
