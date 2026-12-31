package tn.esprit.pharmap.notification.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record NotificationRequest(
	String recipientKeycloakId,
	String audienceRole,
	@NotBlank(message = "Le type est obligatoire") String type,
	@NotBlank(message = "Le titre est obligatoire") String title,
	@NotBlank(message = "Le message est obligatoire") String message,
	String referenceId,
	@NotNull(message = "Le payload est obligatoire") Map<String, Object> payload) {
}
