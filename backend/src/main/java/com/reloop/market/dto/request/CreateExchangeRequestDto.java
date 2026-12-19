package com.reloop.market.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateExchangeRequestDto(
    @NotNull(message = "Requested quantity is required")
    @DecimalMin(value = "0.001", message = "Requested quantity must be positive")
    @Digits(integer = 9, fraction = 3, message = "Requested quantity can have up to 9 integer digits and 3 decimals")
    BigDecimal requestedQty,

    @Size(max = 1000, message = "Proposed terms must be at most 1000 characters")
    String proposedTerms
) {}
