package com.finora.notification;

import com.finora.common.error.FinoraException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            NotificationPreferenceRepository preferenceRepository
    ) {
        this.notificationRepository = notificationRepository;
        this.preferenceRepository = preferenceRepository;
    }

    public record NotificationResponse(
            UUID id,
            NotificationType type,
            String title,
            String message,
            String referenceType,
            UUID referenceId,
            boolean read,
            Instant readAt,
            Instant createdAt
    ) {
        static NotificationResponse from(Notification n) {
            return new NotificationResponse(
                    n.getId(), n.getType(), n.getTitle(), n.getMessage(),
                    n.getReferenceType(), n.getReferenceId(), n.isRead(), n.getReadAt(), n.getCreatedAt()
            );
        }
    }

    public record NotificationsPageResponse(
            List<NotificationResponse> content,
            long unreadCount,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record PreferenceResponse(
            boolean budgetAlertsEnabled,
            boolean recurringRemindersEnabled,
            boolean savingsAlertsEnabled,
            boolean emailNotificationsEnabled
    ) {
        static PreferenceResponse from(NotificationPreference p) {
            return new PreferenceResponse(
                    p.isBudgetAlertsEnabled(),
                    p.isRecurringRemindersEnabled(),
                    p.isSavingsAlertsEnabled(),
                    p.isEmailNotificationsEnabled()
            );
        }
    }

    public record UpdatePreferenceRequest(
            Boolean budgetAlertsEnabled,
            Boolean recurringRemindersEnabled,
            Boolean savingsAlertsEnabled,
            Boolean emailNotificationsEnabled
    ) {}

    @Transactional(readOnly = true)
    public NotificationsPageResponse listNotifications(UUID userId, boolean unreadOnly, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        Page<Notification> result = unreadOnly
                ? notificationRepository.findByUserIdAndReadFalseOrderByCreatedAtDesc(userId, pageable)
                : notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        long unreadCount = notificationRepository.countByUserIdAndReadFalse(userId);

        return new NotificationsPageResponse(
                result.getContent().stream().map(NotificationResponse::from).toList(),
                unreadCount,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional
    public NotificationResponse markRead(UUID userId, UUID notificationId) {
        Notification n = notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> FinoraException.notFound("notification-not-found", "Notification not found."));
        if (!n.isRead()) {
            n.setRead(true);
            n.setReadAt(Instant.now());
            n = notificationRepository.save(n);
        }
        return NotificationResponse.from(n);
    }

    @Transactional
    public void markAllRead(UUID userId) {
        notificationRepository.markAllReadByUserId(userId, Instant.now());
    }

    @Transactional
    public PreferenceResponse getPreferences(UUID userId) {
        return PreferenceResponse.from(getOrCreatePref(userId));
    }

    @Transactional
    public PreferenceResponse updatePreferences(UUID userId, UpdatePreferenceRequest request) {
        NotificationPreference pref = getOrCreatePref(userId);
        if (request.budgetAlertsEnabled() != null) pref.setBudgetAlertsEnabled(request.budgetAlertsEnabled());
        if (request.recurringRemindersEnabled() != null) pref.setRecurringRemindersEnabled(request.recurringRemindersEnabled());
        if (request.savingsAlertsEnabled() != null) pref.setSavingsAlertsEnabled(request.savingsAlertsEnabled());
        if (request.emailNotificationsEnabled() != null) pref.setEmailNotificationsEnabled(request.emailNotificationsEnabled());
        return PreferenceResponse.from(preferenceRepository.save(pref));
    }

    @Transactional
    public void notifyUser(
            UUID userId,
            NotificationType type,
            String title,
            String message,
            String referenceType,
            UUID referenceId
    ) {
        NotificationPreference pref = getOrCreatePref(userId);
        boolean enabled = switch (type) {
            case BUDGET_80, BUDGET_100 -> pref.isBudgetAlertsEnabled();
            case RECURRING_REMINDER, RECURRING_FAILED -> pref.isRecurringRemindersEnabled();
            case SAVINGS_COMPLETED -> pref.isSavingsAlertsEnabled();
        };
        if (!enabled) return;

        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setReferenceType(referenceType);
        n.setReferenceId(referenceId);
        notificationRepository.save(n);
    }

    private NotificationPreference getOrCreatePref(UUID userId) {
        return preferenceRepository.findById(userId).orElseGet(() -> {
            NotificationPreference p = new NotificationPreference();
            p.setUserId(userId);
            return preferenceRepository.save(p);
        });
    }
}
