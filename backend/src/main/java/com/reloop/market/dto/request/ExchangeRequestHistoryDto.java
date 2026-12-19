package com.reloop.market.dto.request;

import com.reloop.market.entity.enums.NegotiationAction;
import com.reloop.market.entity.enums.Role;

import java.math.BigDecimal;
import java.time.Instant;

public record ExchangeRequestHistoryDto(
    Long id,
    Long actorUserId,
    String actorName,
    Role actorRole,
    NegotiationAction action,
    BigDecimal proposedQty,
    String proposedTerms,
    String note,
    Instant createdAt
) {}
