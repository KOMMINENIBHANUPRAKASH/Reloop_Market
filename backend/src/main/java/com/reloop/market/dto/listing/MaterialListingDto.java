package com.reloop.market.dto.listing;

import com.reloop.market.entity.enums.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

public record MaterialListingDto(
    Long id,
    Long supplierId,
    Long supplierUserId,
    String supplierOrganizationName,
    String supplierBusinessType,
    VerificationStatus supplierVerificationStatus,
    String title,
    MaterialCategory category,
    String description,
    String composition,
    String dimensions,
    BigDecimal quantity,
    BigDecimal availableQuantity,
    BigDecimal reservedQuantity,
    MaterialUnit unit,
    ConditionGrade conditionGrade,
    String location,
    String areaCode,
    BigDecimal latitude,
    BigDecimal longitude,
    Double distanceKm,
    String pickupTerms,
    LocalDateTime pickupWindowStart,
    LocalDateTime pickupWindowEnd,
    ListingStatus status,
    boolean editable,
    List<ListingImageDto> images,
    Instant createdAt,
    Instant updatedAt,
    String message
) {}
