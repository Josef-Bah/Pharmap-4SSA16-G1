package tn.esprit.pharmap.reservation.web;

import tn.esprit.pharmap.reservation.domain.Reservation;
import tn.esprit.pharmap.reservation.domain.ReservationStatus;

import java.time.Instant;

public record ReservationResponse(
	Long id,
	String patientKeycloakId,
	Long pharmacyId,
	Long drugId,
	Integer quantity,
	Long prescriptionId,
	ReservationStatus status,
	Instant createdAt,
	Instant expiresAt
) {
	public static ReservationResponse from(Reservation reservation) {
		return new ReservationResponse(
			reservation.getId(),
			reservation.getPatientKeycloakId(),
			reservation.getPharmacyId(),
			reservation.getDrugId(),
			reservation.getQuantity(),
			reservation.getPrescriptionId(),
			reservation.getStatus(),
			reservation.getCreatedAt(),
			reservation.getExpiresAt()
		);
	}
}
