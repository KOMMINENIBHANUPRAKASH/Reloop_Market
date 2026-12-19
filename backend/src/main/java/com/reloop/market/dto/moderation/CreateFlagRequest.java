package com.reloop.market.dto.moderation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateFlagRequest(
    @NotBlank(message = "Flag reason is required")
    @Size(max = 120, message = "Reason must be at most 120 characters")
    String reason,

    @Size(max = 1000, message = "Details must be at most 1000 characters")
    String details
) {}
