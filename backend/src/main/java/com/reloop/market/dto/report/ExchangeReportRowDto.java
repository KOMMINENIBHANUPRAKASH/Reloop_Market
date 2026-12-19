package com.reloop.market.dto.report;

import com.reloop.market.entity.enums.ExchangeStatus;
import com.reloop.market.entity.enums.MaterialCategory;
import com.reloop.market.entity.enums.MaterialUnit;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

public record ExchangeReportRowDto(
    Long exchangeId,
    Long requestId,
    Long listingId,
    String listingTitle,
    MaterialCategory category,
    MaterialUnit unit,
    String supplierOrganization,
    String buyerOrganization,
    BigDecimal agreedQty,
    BigDecimal verifiedQty,
    ExchangeStatus status,
    LocalDateTime pickupSlot,
    LocalDateTime confirmedAt,
    Instant createdAt
) {}
