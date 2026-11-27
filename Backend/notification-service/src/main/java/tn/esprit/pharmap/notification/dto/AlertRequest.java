package tn.esprit.pharmap.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AlertRequest(
        @NotBlank String patientId,
        @NotNull Long drugId,
        String city,
        int radiusKm
) {}
