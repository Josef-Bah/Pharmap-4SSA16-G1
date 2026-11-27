package tn.esprit.pharmap.reservation.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ReservationRequest(
	@NotNull(message = "La pharmacie est obligatoire") Long pharmacyId,
	@NotNull(message = "Le médicament est obligatoire") Long drugId,
	@NotNull(message = "La quantité est obligatoire") @Positive(message = "La quantité doit être positive") Integer quantity,
	Long prescriptionId
) {
}
