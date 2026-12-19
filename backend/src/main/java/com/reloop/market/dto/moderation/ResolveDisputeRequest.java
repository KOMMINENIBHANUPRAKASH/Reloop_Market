package com.reloop.market.dto.moderation;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ResolveDisputeRequest(
    @NotNull(message = "Resolution action is required (VERIFY or CANCEL_EXCHANGE)")
    DisputeAction action,

    @DecimalMin(value = "0.000", message = "Verified quantity cannot be negative")
    @Digits(integer = 9, fraction = 3, message = "Verified quantity can have up to 9 integer digits and 3 decimals")
    BigDecimal verifiedQty,

    @NotBlank(message = "Resolution notes are required")
    @Size(max = 1000, message = "Resolution notes must be at most 1000 characters")
    String resolutionNotes
) {
    public enum DisputeAction {
        VERIFY,
        CANCEL_EXCHANGE
    }
}
