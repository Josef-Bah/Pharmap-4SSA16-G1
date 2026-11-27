package tn.esprit.pharmap.pharmacy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.pharmap.pharmacy.event.DutyChangedEvent;
import tn.esprit.pharmap.pharmacy.exception.DuplicateLicenseException;
import tn.esprit.pharmap.pharmacy.exception.InvalidRequestException;
import tn.esprit.pharmap.pharmacy.exception.ResourceNotFoundException;
import tn.esprit.pharmap.pharmacy.model.DutySchedule;
import tn.esprit.pharmap.pharmacy.model.OpeningHours;
import tn.esprit.pharmap.pharmacy.model.Pharmacy;
import tn.esprit.pharmap.pharmacy.repository.PharmacyRepository;
import tn.esprit.pharmap.pharmacy.web.dto.DutyRequest;
import tn.esprit.pharmap.pharmacy.web.dto.DutyResponse;
import tn.esprit.pharmap.pharmacy.web.dto.OpeningHoursRequest;
import tn.esprit.pharmap.pharmacy.web.dto.OpeningHoursResponse;
import tn.esprit.pharmap.pharmacy.web.dto.PharmacyRequest;
import tn.esprit.pharmap.pharmacy.web.dto.PharmacyResponse;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PharmacyService {

    public static final double DEFAULT_RADIUS_KM = 5.0;
    public static final double MAX_RADIUS_KM = 100.0;

    private final PharmacyRepository repository;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    // ------------------------------------------------------------------ queries

    public List<PharmacyResponse> list(String city) {
        List<Pharmacy> pharmacies = (city == null || city.isBlank())
                ? repository.findAllByOrderByNameAsc()
                : repository.findByCityIgnoreCaseOrderByNameAsc(city.trim());
        return pharmacies.stream().map(PharmacyMapper::toSummary).toList();
    }

    public PharmacyResponse get(Long id) {
        return PharmacyMapper.toDetail(find(id), today());
    }

    /** Pharmacies within {@code radiusKm} of the point, closest first. */
    public List<PharmacyResponse> nearby(double lat, double lng, double radiusKm) {
        if (Double.isNaN(lat) || lat < -90 || lat > 90) {
            throw new InvalidRequestException("lat must be between -90 and 90");
        }
        if (Double.isNaN(lng) || lng < -180 || lng > 180) {
            throw new InvalidRequestException("lng must be between -180 and 180");
        }
        if (Double.isNaN(radiusKm) || radiusKm <= 0 || radiusKm > MAX_RADIUS_KM) {
            throw new InvalidRequestException("radius must be greater than 0 and at most " + (int) MAX_RADIUS_KM + " (km)");
        }
        GeoUtils.BoundingBox box = GeoUtils.boundingBox(lat, lng, radiusKm);
        return repository.findInBoundingBox(box.minLat(), box.maxLat(), box.minLng(), box.maxLng()).stream()
                .map(p -> Map.entry(p, GeoUtils.distanceKm(lat, lng, p.getLatitude(), p.getLongitude())))
                .filter(e -> e.getValue() <= radiusKm)
                .sorted(Map.Entry.comparingByValue())
                .map(e -> PharmacyMapper.toSummary(e.getKey(), round2(e.getValue())))
                .toList();
    }

    /** Pharmacies on duty on {@code date} (today in Tunisia when null). */
    public List<PharmacyResponse> onDuty(LocalDate date) {
        return repository.findOnDuty(date != null ? date : today()).stream()
                .map(PharmacyMapper::toSummary)
                .toList();
    }

    // ----------------------------------------------------------------- pharmacy

    @Transactional
    public PharmacyResponse create(PharmacyRequest request) {
        String license = request.licenseNumber().trim();
        if (repository.existsByLicenseNumberIgnoreCase(license)) {
            throw new DuplicateLicenseException(license);
        }
        Pharmacy pharmacy = new Pharmacy();
        PharmacyMapper.apply(pharmacy, request);
        pharmacy.setPharmacistKeycloakId(PharmacyMapper.blankToNull(request.pharmacistKeycloakId()));
        return PharmacyMapper.toSummary(repository.saveAndFlush(pharmacy));
    }

    @Transactional
    public PharmacyResponse update(Long id, PharmacyRequest request) {
        Pharmacy pharmacy = find(id);
        String license = request.licenseNumber().trim();
        if (repository.existsByLicenseNumberIgnoreCaseAndIdNot(license, id)) {
            throw new DuplicateLicenseException(license);
        }
        PharmacyMapper.apply(pharmacy, request);
        String pharmacist = PharmacyMapper.blankToNull(request.pharmacistKeycloakId());
        if (pharmacist != null) {
            pharmacy.setPharmacistKeycloakId(pharmacist);
        }
        return PharmacyMapper.toSummary(repository.saveAndFlush(pharmacy));
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(find(id));
    }

    // ------------------------------------------------------------------- duties

    public List<DutyResponse> duties(Long pharmacyId) {
        return find(pharmacyId).getDutySchedules().stream().map(PharmacyMapper::toDuty).toList();
    }

    @Transactional
    public DutyResponse addDuty(Long pharmacyId, DutyRequest request) {
        if (request.endDate().isBefore(request.startDate())) {
            throw new InvalidRequestException("endDate must be on or after startDate");
        }
        Pharmacy pharmacy = find(pharmacyId);
        DutySchedule duty = new DutySchedule(request.startDate(), request.endDate());
        pharmacy.addDutySchedule(duty);
        repository.flush(); // assigns the generated id
        publishDutyChange(DutyChangedEvent.Action.ADDED, pharmacy, duty);
        return PharmacyMapper.toDuty(duty);
    }

    @Transactional
    public void removeDuty(Long pharmacyId, Long dutyId) {
        Pharmacy pharmacy = find(pharmacyId);
        DutySchedule duty = pharmacy.getDutySchedules().stream()
                .filter(d -> d.getId().equals(dutyId))
                .findFirst()
                .orElseThrow(() -> ResourceNotFoundException.duty(pharmacyId, dutyId));
        pharmacy.removeDutySchedule(duty);
        publishDutyChange(DutyChangedEvent.Action.REMOVED, pharmacy, duty);
    }

    // ------------------------------------------------------------ opening hours

    public List<OpeningHoursResponse> openingHours(Long pharmacyId) {
        return PharmacyMapper.toHours(find(pharmacyId).getOpeningHours());
    }

    /** Replaces the whole weekly schedule. */
    @Transactional
    public List<OpeningHoursResponse> replaceOpeningHours(Long pharmacyId, List<OpeningHoursRequest> slots) {
        validateSlots(slots);
        Pharmacy pharmacy = find(pharmacyId);
        pharmacy.getOpeningHours().clear();
        slots.forEach(s -> pharmacy.addOpeningHours(new OpeningHours(s.dayOfWeek(), s.openTime(), s.closeTime())));
        repository.flush();
        return PharmacyMapper.toHours(pharmacy.getOpeningHours());
    }

    private static void validateSlots(List<OpeningHoursRequest> slots) {
        Map<DayOfWeek, List<OpeningHoursRequest>> byDay = new EnumMap<>(DayOfWeek.class);
        for (OpeningHoursRequest slot : slots) {
            if (!slot.closeTime().isAfter(slot.openTime())) {
                throw new InvalidRequestException(
                        "closeTime must be after openTime for " + slot.dayOfWeek() + " (" + slot.openTime() + " - " + slot.closeTime() + ")");
            }
            byDay.computeIfAbsent(slot.dayOfWeek(), d -> new java.util.ArrayList<>()).add(slot);
        }
        byDay.forEach((day, daySlots) -> {
            List<OpeningHoursRequest> sorted = daySlots.stream()
                    .sorted(Comparator.comparing(OpeningHoursRequest::openTime))
                    .toList();
            for (int i = 1; i < sorted.size(); i++) {
                if (sorted.get(i).openTime().isBefore(sorted.get(i - 1).closeTime())) {
                    throw new InvalidRequestException("Opening slots overlap on " + day);
                }
            }
        });
    }

    // ------------------------------------------------------------------ helpers

    private Pharmacy find(Long id) {
        return repository.findById(id).orElseThrow(() -> ResourceNotFoundException.pharmacy(id));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private void publishDutyChange(DutyChangedEvent.Action action, Pharmacy pharmacy, DutySchedule duty) {
        events.publishEvent(new DutyChangedEvent(action, pharmacy.getId(), pharmacy.getName(), pharmacy.getCity(),
                duty.getStartDate(), duty.getEndDate(), Instant.now(clock)));
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
