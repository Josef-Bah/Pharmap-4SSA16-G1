package tn.esprit.pharmap.notification.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AlertRequest(
        @NotNull Long drugId,
        String city,
        @Min(0) @Max(500)
        int radiusKm
) {}
