package com.reloop.market.dto.request;

import com.reloop.market.entity.enums.ExchangeRequestStatus;
import com.reloop.market.entity.enums.ExchangeStatus;
import com.reloop.market.entity.enums.MaterialUnit;
import com.reloop.market.entity.enums.PendingActorRole;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ExchangeRequestDto(
    Long id,
    Long listingId,
    String listingTitle,
    BigDecimal listingAvailableQty,
    MaterialUnit listingUnit,
    Long supplierProfileId,
    Long supplierUserId,
    String supplierOrganizationName,
    Long buyerProfileId,
    Long buyerUserId,
    String buyerOrganizationName,
    BigDecimal requestedQty,
    String proposedTerms,
    ExchangeRequestStatus status,
    PendingActorRole pendingActorRole,
    Long exchangeId,
    ExchangeStatus exchangeStatus,
    List<ExchangeRequestHistoryDto> history,
    Instant createdAt,
    Instant updatedAt,
    String message
) {}
