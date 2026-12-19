package com.reloop.market.dto.exchange;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record HandoverConfirmationRequest(
    @NotNull(message = "Confirmed quantity is required")
    @DecimalMin(value = "0.000", message = "Confirmed quantity cannot be negative")
    @Digits(integer = 9, fraction = 3, message = "Confirmed quantity can have up to 9 integer digits and 3 decimals")
    BigDecimal confirmedQty,

    @Size(max = 500, message = "Notes must be at most 500 characters")
    String notes,

    @Size(max = 500, message = "Proof URL must be at most 500 characters")
    String proofUrl
) {}
