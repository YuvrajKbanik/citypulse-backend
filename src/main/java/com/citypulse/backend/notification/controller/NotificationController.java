package com.citypulse.backend.notification.controller;

import com.citypulse.backend.common.security.UserDetailsImpl;
import com.citypulse.backend.notification.service.NotificationService;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<?> getNotifications(
            @AuthenticationPrincipal UserDetailsImpl user,
            Pageable pageable) {
        var page = notificationService.getNotifications(user.getId(), pageable);
        var items = page.getContent().stream().map(n -> Map.of(
                "notificationId", n.getId(),
                "type", n.getType(),
                "title", n.getTitle(),
                "message", n.getMessage(),
                "read", n.isRead(),
                "createdAt", n.getCreatedAt()
        )).toList();
        return ResponseEntity.ok(Map.of("content", items));
    }

    @GetMapping("/unread/count")
    public ResponseEntity<Map<String, Long>> getUnreadCount(
            @AuthenticationPrincipal UserDetailsImpl user) {
        return ResponseEntity.ok(Map.of("count", notificationService.getUnreadCount(user.getId())));
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<Void> markAsRead(
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable UUID notificationId) {
        notificationService.markAsRead(notificationId, user.getId());
        return ResponseEntity.noContent().build();
    }
}
