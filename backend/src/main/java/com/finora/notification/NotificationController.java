package com.finora.notification;

import com.finora.common.security.AuthenticatedUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public NotificationService.NotificationsPageResponse listNotifications(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return notificationService.listNotifications(currentUser.id(), unreadOnly, page, size);
    }

    @PatchMapping("/{id}/read")
    public NotificationService.NotificationResponse markRead(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        return notificationService.markRead(currentUser.id(), id);
    }

    @PostMapping("/read-all")
    public ResponseEntity<Void> markAllRead(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        notificationService.markAllRead(currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/preferences")
    public NotificationService.PreferenceResponse getPreferences(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return notificationService.getPreferences(currentUser.id());
    }

    @PatchMapping("/preferences")
    public NotificationService.PreferenceResponse updatePreferences(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestBody NotificationService.UpdatePreferenceRequest request
    ) {
        return notificationService.updatePreferences(currentUser.id(), request);
    }
}
