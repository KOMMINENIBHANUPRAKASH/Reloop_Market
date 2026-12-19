package com.reloop.market.service;

import com.reloop.market.entity.Notification;
import com.reloop.market.entity.User;
import com.reloop.market.entity.enums.Role;
import com.reloop.market.repository.NotificationRepository;
import com.reloop.market.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationHelperService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationHelperService(
        NotificationRepository notificationRepository,
        UserRepository userRepository
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void notifyUser(User recipient, String type, String title, String message, String refType, Long refId) {
        Notification notification = new Notification();
        notification.setUser(recipient);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message.length() > 600 ? message.substring(0, 597) + "..." : message);
        notification.setReferenceType(refType);
        notification.setReferenceId(refId);
        notification.setIsRead(false);
        notificationRepository.save(notification);
    }

    @Transactional
    public void notifyVerifiers(String type, String title, String message, String refType, Long refId) {
        List<User> verifiers = userRepository.findByRole(Role.VERIFIER);
        for (User verifier : verifiers) {
            notifyUser(verifier, type, title, message, refType, refId);
        }
    }
}
