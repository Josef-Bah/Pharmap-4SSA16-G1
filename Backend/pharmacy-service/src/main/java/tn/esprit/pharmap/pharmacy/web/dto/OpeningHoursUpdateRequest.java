package tn.esprit.pharmap.pharmacy.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Body of PUT /api/pharmacies/{id}/opening-hours: the complete weekly schedule (an empty list clears it). */
public record OpeningHoursUpdateRequest(
        @NotNull @Size(max = 21) List<@Valid @NotNull OpeningHoursRequest> openingHours) {
}
