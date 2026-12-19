package com.reloop.market.dto.listing;

import com.reloop.market.entity.enums.ListingStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateListingStatusRequest(
    @NotNull(message = "Status is required (ACTIVE or PAUSED)")
    ListingStatus status
) {}
