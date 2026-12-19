package com.reloop.market.dto.exchange;

import com.reloop.market.entity.enums.ExchangeStatus;
import com.reloop.market.entity.enums.MaterialCategory;
import com.reloop.market.entity.enums.MaterialUnit;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

public record ExchangeDto(
    Long id,
    Long requestId,
    Long listingId,
    String listingTitle,
    MaterialCategory listingCategory,
    MaterialUnit listingUnit,
    String listingLocation,
    LocalDateTime listingPickupWindowStart,
    LocalDateTime listingPickupWindowEnd,
    Long supplierUserId,
    String supplierOrganizationName,
    Long buyerUserId,
    String buyerOrganizationName,
    BigDecimal agreedQty,
    LocalDateTime pickupSlot,
    String pickupNotes,
    Long scheduledByUserId,
    ExchangeStatus status,
    HandoverProofDto handoverProof,
    Instant createdAt,
    Instant updatedAt,
    String message
) {}
