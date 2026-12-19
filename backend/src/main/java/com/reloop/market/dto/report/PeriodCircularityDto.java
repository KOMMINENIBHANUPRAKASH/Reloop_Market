package com.reloop.market.dto.report;

import java.math.BigDecimal;

public record PeriodCircularityDto(
    String period,
    BigDecimal listedQuantity,
    BigDecimal requestedQuantity,
    BigDecimal reservedQuantity,
    BigDecimal verifiedExchangedQuantity,
    long submittedEventsCount,
    long approvedEventsCount,
    long verifiedEventsCount
) {}
