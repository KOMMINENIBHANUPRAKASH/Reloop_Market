package com.reloop.market.dto.exchange;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record ScheduleExchangeRequest(
    @NotNull(message = "Pickup slot date and time is required")
    LocalDateTime pickupSlot,

    @Size(max = 500, message = "Pickup notes must be at most 500 characters")
    String pickupNotes
) {}
