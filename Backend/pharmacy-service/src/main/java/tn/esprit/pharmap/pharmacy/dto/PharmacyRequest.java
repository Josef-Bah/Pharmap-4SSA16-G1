package tn.esprit.pharmap.pharmacy.dto;

import jakarta.validation.constraints.NotBlank;

public record PharmacyRequest(
        @NotBlank String name,
        @NotBlank String city,
        @NotBlank String address,
        String phone,
        Boolean active
) {
}
