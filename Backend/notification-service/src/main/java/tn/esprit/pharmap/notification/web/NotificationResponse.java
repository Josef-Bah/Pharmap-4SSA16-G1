package tn.esprit.pharmap.notification.web;

import tn.esprit.pharmap.notification.domain.Notification;

import java.time.Instant;
import java.util.Map;

public record NotificationResponse(
	String id, String recipientKeycloakId, String audienceRole, String type,
	String title, String message, String referenceId, Map<String, Object> payload,
	boolean read, Instant createdAt) {
	public static NotificationResponse from(Notification notification) {
		return new NotificationResponse(notification.getId(),
			notification.getRecipientKeycloakId(), notification.getAudienceRole(),
			notification.getType(), notification.getTitle(), notification.getMessage(),
			notification.getReferenceId(), notification.getPayload(),
			notification.isRead(), notification.getCreatedAt());
	}
}
