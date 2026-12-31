package tn.esprit.pharmap.notification.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AlertRequest(
	@NotNull(message = "Le médicament est obligatoire") Long drugId,
	String city,
	@Positive(message = "Le rayon doit être positif") Double radiusKm) {
}
