package com.reloop.market.dto.notification;

import java.util.List;

public record NotificationInboxDto(
    long unreadCount,
    List<NotificationDto> items
) {}
