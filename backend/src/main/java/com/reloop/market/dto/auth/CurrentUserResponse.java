package com.reloop.market.dto.auth;

public record CurrentUserResponse(
    UserSummaryDto user,
    BusinessProfileDto businessProfile
) {}
