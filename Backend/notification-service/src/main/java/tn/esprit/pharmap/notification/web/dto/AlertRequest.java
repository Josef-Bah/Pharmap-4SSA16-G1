package tn.esprit.pharmap.notification.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AlertRequest(
        @Schema(example = "1") @NotNull @Positive Long drugId,
        @Schema(description = "Empty for every city", example = "Tunis") @Size(max = 80) String city) {
}
