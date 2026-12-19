package com.reloop.market.service;

import com.reloop.market.dto.notification.NotificationDto;
import com.reloop.market.dto.notification.NotificationInboxDto;
import com.reloop.market.entity.Notification;
import com.reloop.market.exception.ForbiddenException;
import com.reloop.market.exception.ResourceNotFoundException;
import com.reloop.market.repository.NotificationRepository;
import com.reloop.market.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public NotificationInboxDto getInbox(UserPrincipal principal) {
        List<Notification> entities = notificationRepository.findByUserIdOrderByCreatedAtDesc(principal.getId());
        long unread = notificationRepository.countByUserIdAndIsReadFalse(principal.getId());
        List<NotificationDto> items = entities.stream()
            .map(NotificationService::toDto)
            .toList();
        return new NotificationInboxDto(unread, items);
    }

    @Transactional
    public NotificationDto markRead(Long id, UserPrincipal principal) {
        Notification n = notificationRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + id));
        if (!n.getUser().getId().equals(principal.getId())) {
            throw new ForbiddenException("Cannot modify another user's notification");
        }
        n.setIsRead(Boolean.TRUE);
        return toDto(notificationRepository.save(n));
    }

    @Transactional
    public int markAllRead(UserPrincipal principal) {
        return notificationRepository.markAllAsReadByUserId(principal.getId());
    }

    private static NotificationDto toDto(Notification n) {
        return new NotificationDto(
            n.getId(),
            n.getType(),
            n.getTitle(),
            n.getMessage(),
            n.getReferenceType(),
            n.getReferenceId(),
            n.getIsRead(),
            n.getCreatedAt()
        );
    }
}
