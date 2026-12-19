package com.reloop.market.dto.moderation;

import com.reloop.market.entity.enums.FlagStatus;
import com.reloop.market.entity.enums.ListingStatus;
import com.reloop.market.entity.enums.MaterialCategory;

import java.time.Instant;
import java.time.LocalDateTime;

public record ListingFlagDto(
    Long id,
    Long listingId,
    String listingTitle,
    MaterialCategory listingCategory,
    ListingStatus listingStatus,
    String supplierOrganizationName,
    Long reporterId,
    String reporterName,
    String reason,
    String details,
    FlagStatus status,
    Long reviewerId,
    String reviewerName,
    String resolutionNotes,
    LocalDateTime reviewedAt,
    Instant createdAt,
    String message
) {}
