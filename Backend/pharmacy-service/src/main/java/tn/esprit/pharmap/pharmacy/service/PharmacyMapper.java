package tn.esprit.pharmap.pharmacy.service;

import tn.esprit.pharmap.pharmacy.model.DutySchedule;
import tn.esprit.pharmap.pharmacy.model.OpeningHours;
import tn.esprit.pharmap.pharmacy.model.Pharmacy;
import tn.esprit.pharmap.pharmacy.web.dto.DutyResponse;
import tn.esprit.pharmap.pharmacy.web.dto.OpeningHoursResponse;
import tn.esprit.pharmap.pharmacy.web.dto.PharmacyRequest;
import tn.esprit.pharmap.pharmacy.web.dto.PharmacyResponse;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/** Entity <-> DTO conversion. Must be called inside a transaction (lazy associations). */
final class PharmacyMapper {

    private static final Comparator<OpeningHours> WEEK_ORDER =
            Comparator.comparing(OpeningHours::getDayOfWeek).thenComparing(OpeningHours::getOpenTime);

    private PharmacyMapper() {
    }

    /** Copies the editable fields. The pharmacist assignment is handled by the caller. */
    static void apply(Pharmacy target, PharmacyRequest request) {
        target.setName(request.name().trim());
        target.setAddress(request.address().trim());
        target.setCity(request.city().trim());
        target.setLatitude(request.latitude());
        target.setLongitude(request.longitude());
        target.setPhone(blankToNull(request.phone()));
        target.setLicenseNumber(request.licenseNumber().trim());
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Summary view used by list endpoints (no associations loaded). */
    static PharmacyResponse toSummary(Pharmacy p) {
        return toSummary(p, null);
    }

    static PharmacyResponse toSummary(Pharmacy p, Double distanceKm) {
        return new PharmacyResponse(p.getId(), p.getName(), p.getAddress(), p.getCity(),
                p.getLatitude(), p.getLongitude(), p.getPhone(), p.getLicenseNumber(),
                p.getPharmacistKeycloakId(), distanceKm, null, null);
    }

    /** Detail view: summary + weekly opening hours + duties that are current or in the future. */
    static PharmacyResponse toDetail(Pharmacy p, LocalDate today) {
        List<DutyResponse> upcoming = p.getDutySchedules().stream()
                .filter(d -> !d.getEndDate().isBefore(today))
                .map(PharmacyMapper::toDuty)
                .toList();
        return new PharmacyResponse(p.getId(), p.getName(), p.getAddress(), p.getCity(),
                p.getLatitude(), p.getLongitude(), p.getPhone(), p.getLicenseNumber(),
                p.getPharmacistKeycloakId(), null, toHours(p.getOpeningHours()), upcoming);
    }

    static List<OpeningHoursResponse> toHours(List<OpeningHours> hours) {
        return hours.stream()
                .sorted(WEEK_ORDER)
                .map(h -> new OpeningHoursResponse(h.getId(), h.getDayOfWeek(), h.getOpenTime(), h.getCloseTime()))
                .toList();
    }

    static DutyResponse toDuty(DutySchedule d) {
        return new DutyResponse(d.getId(), d.getPharmacy().getId(), d.getStartDate(), d.getEndDate());
    }
}
