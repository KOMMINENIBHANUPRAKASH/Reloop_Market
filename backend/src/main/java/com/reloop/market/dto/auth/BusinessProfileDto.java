package com.reloop.market.dto.auth;

import com.reloop.market.entity.enums.VerificationStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record BusinessProfileDto(
    Long id,
    Long userId,
    String organizationName,
    String businessType,
    VerificationStatus verificationStatus,
    String serviceArea,
    String areaCode,
    BigDecimal latitude,
    BigDecimal longitude,
    Instant createdAt,
    Instant updatedAt
) {}
