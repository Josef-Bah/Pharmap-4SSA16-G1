package tn.esprit.pharmap.pharmacy.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of POST /api/pharmacies and PUT /api/pharmacies/{id}. */
public record PharmacyRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 255) String address,
        @NotBlank @Size(max = 80) String city,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
        @Pattern(regexp = "^\\+?[0-9 ]{8,15}$", message = "must be 8 to 15 digits (optional leading +, spaces allowed)")
        String phone,
        @NotBlank @Size(max = 50) String licenseNumber,
        @Size(max = 64)
        @Schema(description = "Keycloak subject of the managing pharmacist. On update, omitted/null leaves the current value unchanged.")
        String pharmacistKeycloakId) {
}
