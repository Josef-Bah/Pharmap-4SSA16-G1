package tn.esprit.pharmap.notification.web;

import tn.esprit.pharmap.notification.domain.Alert;

import java.time.Instant;

public record AlertResponse(String id, String patientKeycloakId, Long drugId,
							String city, Double radiusKm, boolean active,
							Instant createdAt) {
	public static AlertResponse from(Alert alert) {
		return new AlertResponse(alert.getId(), alert.getPatientKeycloakId(),
			alert.getDrugId(), alert.getCity(), alert.getRadiusKm(),
			alert.isActive(), alert.getCreatedAt());
	}
}
