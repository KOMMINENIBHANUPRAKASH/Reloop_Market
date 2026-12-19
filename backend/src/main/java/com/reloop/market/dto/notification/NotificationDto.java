package com.reloop.market.dto.notification;

import java.time.Instant;
import java.util.List;

public record NotificationDto(
    Long id,
    String type,
    String title,
    String message,
    String referenceType,
    Long referenceId,
    Boolean isRead,
    Instant createdAt
) {}
