package com.reloop.market.dto.auth;

import com.reloop.market.entity.enums.Role;

import java.time.Instant;

public record UserSummaryDto(
    Long id,
    String name,
    String email,
    Role role,
    Instant createdAt
) {}
