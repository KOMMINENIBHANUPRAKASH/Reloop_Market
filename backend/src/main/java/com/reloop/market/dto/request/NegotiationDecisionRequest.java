package com.reloop.market.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record NegotiationDecisionRequest(
    @NotNull(message = "Action is required (ACCEPT, REJECT, COUNTER, or CANCEL)")
    RequestDecisionAction action,

    @DecimalMin(value = "0.001", message = "Revised quantity must be positive")
    @Digits(integer = 9, fraction = 3, message = "Revised quantity can have up to 9 integer digits and 3 decimals")
    BigDecimal revisedQty,

    @Size(max = 1000, message = "Proposed terms must be at most 1000 characters")
    String proposedTerms,

    @Size(max = 500, message = "Note must be at most 500 characters")
    String note
) {
    public enum RequestDecisionAction {
        ACCEPT,
        REJECT,
        COUNTER,
        CANCEL
    }
}
