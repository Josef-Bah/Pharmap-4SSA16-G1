package tn.esprit.pharmap.pharmacy.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Pharmacy as exposed by the API. {@code distanceKm} is only set by /nearby;
 * {@code openingHours} and {@code upcomingDuties} are only set by the detail endpoint.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PharmacyResponse(
        Long id,
        String name,
        String address,
        String city,
        double latitude,
        double longitude,
        String phone,
        String licenseNumber,
        String pharmacistKeycloakId,
        Double distanceKm,
        List<OpeningHoursResponse> openingHours,
        List<DutyResponse> upcomingDuties) {

    /** Copy without the pharmacist's Keycloak id, which only an ADMIN may see. */
    public PharmacyResponse withoutPharmacist() {
        return new PharmacyResponse(id, name, address, city, latitude, longitude, phone, licenseNumber,
                null, distanceKm, openingHours, upcomingDuties);
    }
}
