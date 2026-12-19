package com.reloop.market.dto.moderation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewFlagRequest(
    @NotNull(message = "Decision is required (DISMISS or REMOVE_LISTING)")
    FlagDecision decision,

    @Size(max = 1000, message = "Resolution notes must be at most 1000 characters")
    String resolutionNotes
) {
    public enum FlagDecision {
        DISMISS,
        REMOVE_LISTING
    }
}
