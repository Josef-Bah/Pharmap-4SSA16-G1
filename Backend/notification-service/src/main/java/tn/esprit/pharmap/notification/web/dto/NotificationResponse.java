package tn.esprit.pharmap.notification.web.dto;

import tn.esprit.pharmap.notification.model.Notification;

import java.time.Instant;
import java.util.Map;

public record NotificationResponse(String id, String type, String title, String message,
                                   Map<String, Object> payload, boolean read, Instant createdAt) {

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.id(), n.type(), n.title(), n.message(), n.payload(), n.read(), n.createdAt());
    }
}
