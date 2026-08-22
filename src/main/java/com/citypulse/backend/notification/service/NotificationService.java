package com.citypulse.backend.notification.service;

import com.citypulse.backend.auth.entity.User;
import com.citypulse.backend.auth.repository.UserRepository;
import com.citypulse.backend.incident.entity.Incident;
import com.citypulse.backend.notification.entity.Notification;
import com.citypulse.backend.notification.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void notify(UUID recipientId, Incident incident, String type, String title, String message) {
        Notification notification = new Notification();
        notification.setRecipient(userRepository.getReferenceById(recipientId));
        notification.setIncident(incident);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setDelivered(true);
        notificationRepository.save(notification);
    }

    public Page<Notification> getNotifications(UUID recipientId, Pageable pageable) {
        return notificationRepository.findByRecipientIdOrderByCreatedAtDesc(recipientId, pageable);
    }

    public long getUnreadCount(UUID recipientId) {
        return notificationRepository.countByRecipientIdAndReadFalse(recipientId);
    }

    @Transactional
    public void markAsRead(UUID notificationId, UUID userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new com.citypulse.backend.common.exception.ResourceNotFoundException("Notification", notificationId));
        if (!notification.getRecipient().getId().equals(userId)) {
            throw new com.citypulse.backend.common.exception.AccessDeniedException("Cannot access this notification");
        }
        notification.setRead(true);
        notification.setReadAt(Instant.now());
        notificationRepository.save(notification);
    }
}
