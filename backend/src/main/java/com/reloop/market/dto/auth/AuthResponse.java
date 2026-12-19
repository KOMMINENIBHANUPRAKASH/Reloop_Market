package com.reloop.market.dto.auth;

public record AuthResponse(
    String token,
    String tokenType,
    long expiresInMs,
    UserSummaryDto user,
    BusinessProfileDto businessProfile
) {}
