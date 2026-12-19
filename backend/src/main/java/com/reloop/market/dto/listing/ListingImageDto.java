package com.reloop.market.dto.listing;

import java.time.Instant;

public record ListingImageDto(
    Long id,
    String fileUrl,
    String originalFilename,
    String contentType,
    Long fileSize,
    Integer displayOrder,
    Instant createdAt
) {}
