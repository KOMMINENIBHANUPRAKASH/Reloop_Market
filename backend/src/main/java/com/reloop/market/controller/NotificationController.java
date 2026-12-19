package com.reloop.market.controller;

import com.reloop.market.dto.notification.NotificationDto;
import com.reloop.market.dto.notification.NotificationInboxDto;
import com.reloop.market.security.UserPrincipal;
import com.reloop.market.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "In-app alerts and read status management")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(summary = "Get current user's notification inbox and unread count")
    public ResponseEntity<NotificationInboxDto> getInbox(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(notificationService.getInbox(principal));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark a notification as read")
    public ResponseEntity<NotificationDto> markRead(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(notificationService.markRead(id, principal));
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Mark all notifications as read for the authenticated user")
    public ResponseEntity<Map<String, Integer>> markAllRead(@AuthenticationPrincipal UserPrincipal principal) {
        int updated = notificationService.markAllRead(principal);
        return ResponseEntity.ok(Map.of("markedRead", updated));
    }
}
