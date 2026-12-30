package tn.esprit.pharmap.pharmacy.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import tn.esprit.pharmap.pharmacy.security.PharmacyAccess;
import tn.esprit.pharmap.pharmacy.service.PharmacyService;
import tn.esprit.pharmap.pharmacy.web.dto.DutyRequest;
import tn.esprit.pharmap.pharmacy.web.dto.DutyResponse;
import tn.esprit.pharmap.pharmacy.web.dto.OpeningHoursResponse;
import tn.esprit.pharmap.pharmacy.web.dto.OpeningHoursUpdateRequest;
import tn.esprit.pharmap.pharmacy.web.dto.PharmacyRequest;
import tn.esprit.pharmap.pharmacy.web.dto.PharmacyResponse;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/pharmacies")
@RequiredArgsConstructor
@Tag(name = "Pharmacies", description = "Pharmacies, opening hours and duty (garde) schedule")
public class PharmacyController {

    private final PharmacyService service;
    private final PharmacyAccess access;

    // ---------------------------------------------------------------- queries

    @GetMapping
    @Operation(summary = "List pharmacies, optionally filtered by city (case-insensitive)")
    @ApiResponse(responseCode = "200", description = "Pharmacies sorted by name")
    public List<PharmacyResponse> list(@RequestParam(required = false) String city) {
        return visible(service.list(city));
    }

    @GetMapping("/nearby")
    @Operation(summary = "Pharmacies within a radius (km) of a position, closest first",
            description = "radius defaults to 5 km, maximum 100 km. Each result carries distanceKm.")
    @ApiResponse(responseCode = "200", description = "Pharmacies sorted by distance")
    @ApiResponse(responseCode = "400", description = "Missing or out-of-range lat / lng / radius")
    public List<PharmacyResponse> nearby(@RequestParam double lat,
                                         @RequestParam double lng,
                                         @RequestParam(defaultValue = "5") double radius) {
        return visible(service.nearby(lat, lng, radius));
    }

    @GetMapping("/on-duty")
    @Operation(summary = "Pharmacies on duty (de garde) on a date",
            description = "date is ISO (yyyy-MM-dd) and defaults to today in Tunisia.")
    @ApiResponse(responseCode = "200", description = "Pharmacies on duty, possibly empty")
    @ApiResponse(responseCode = "400", description = "Malformed date")
    public List<PharmacyResponse> onDuty(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return visible(service.onDuty(date));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Pharmacy detail, with opening hours and upcoming duties")
    @ApiResponse(responseCode = "200", description = "Found")
    @ApiResponse(responseCode = "404", description = "Unknown pharmacy")
    public PharmacyResponse get(@PathVariable Long id) {
        return visible(service.get(id));
    }

    // ------------------------------------------------------------- pharmacies

    @PostMapping
    @Operation(summary = "Create a pharmacy (ADMIN)")
    @ApiResponse(responseCode = "201", description = "Created; Location header points to the new pharmacy")
    @ApiResponse(responseCode = "400", description = "Validation error")
    @ApiResponse(responseCode = "409", description = "License number already used")
    public ResponseEntity<PharmacyResponse> create(@Valid @RequestBody PharmacyRequest request) {
        PharmacyResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@pharmacyAccess.canManage(#id)")
    @Operation(summary = "Update a pharmacy (ADMIN, PHARMACIST)")
    @ApiResponse(responseCode = "200", description = "Updated")
    @ApiResponse(responseCode = "400", description = "Validation error")
    @ApiResponse(responseCode = "404", description = "Unknown pharmacy")
    @ApiResponse(responseCode = "409", description = "License number already used by another pharmacy")
    public PharmacyResponse update(@PathVariable Long id, @Valid @RequestBody PharmacyRequest request) {
        if (request.pharmacistKeycloakId() != null && !access.isAdmin()) {
            throw new AccessDeniedException("Only an administrator can assign the pharmacist");
        }
        return visible(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a pharmacy with its hours and duties (ADMIN)")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "Unknown pharmacy")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ----------------------------------------------------------------- duties

    @GetMapping("/{id}/duties")
    @Operation(summary = "All duty periods of a pharmacy")
    @ApiResponse(responseCode = "200", description = "Duty periods sorted by start date")
    @ApiResponse(responseCode = "404", description = "Unknown pharmacy")
    public List<DutyResponse> duties(@PathVariable Long id) {
        return service.duties(id);
    }

    @PostMapping("/{id}/duties")
    @PreAuthorize("@pharmacyAccess.canManage(#id)")
    @Operation(summary = "Add a duty period (ADMIN, PHARMACIST)",
            description = "Publishes event pharmacy.duty.changed (action ADDED) on exchange pharmap.events.")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "400", description = "Missing date, or endDate before startDate")
    @ApiResponse(responseCode = "404", description = "Unknown pharmacy")
    public ResponseEntity<DutyResponse> addDuty(@PathVariable Long id, @Valid @RequestBody DutyRequest request) {
        DutyResponse created = service.addDuty(id, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{dutyId}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @DeleteMapping("/{id}/duties/{dutyId}")
    @PreAuthorize("@pharmacyAccess.canManage(#id)")
    @Operation(summary = "Remove a duty period (ADMIN, PHARMACIST)",
            description = "Publishes event pharmacy.duty.changed (action REMOVED).")
    @ApiResponse(responseCode = "204", description = "Removed")
    @ApiResponse(responseCode = "404", description = "Unknown pharmacy or duty")
    public ResponseEntity<Void> removeDuty(@PathVariable Long id, @PathVariable Long dutyId) {
        service.removeDuty(id, dutyId);
        return ResponseEntity.noContent().build();
    }

    // ---------------------------------------------------------- opening hours

    @GetMapping("/{id}/opening-hours")
    @Operation(summary = "Weekly opening hours of a pharmacy")
    @ApiResponse(responseCode = "200", description = "Slots sorted by day of week then opening time")
    @ApiResponse(responseCode = "404", description = "Unknown pharmacy")
    public List<OpeningHoursResponse> openingHours(@PathVariable Long id) {
        return service.openingHours(id);
    }

    @PutMapping("/{id}/opening-hours")
    @PreAuthorize("@pharmacyAccess.canManage(#id)")
    @Operation(summary = "Replace the weekly opening hours (ADMIN, PHARMACIST)",
            description = "A day may have several slots (e.g. lunch break) as long as they do not overlap. An empty list clears the schedule.")
    @ApiResponse(responseCode = "200", description = "New schedule")
    @ApiResponse(responseCode = "400", description = "closeTime not after openTime, or overlapping slots")
    @ApiResponse(responseCode = "404", description = "Unknown pharmacy")
    public List<OpeningHoursResponse> replaceOpeningHours(@PathVariable Long id,
                                                          @Valid @RequestBody OpeningHoursUpdateRequest request) {
        return service.replaceOpeningHours(id, request.openingHours());
    }

    // ---------------------------------------------------------------- helpers

    private PharmacyResponse visible(PharmacyResponse pharmacy) {
        return access.isAdmin() ? pharmacy : pharmacy.withoutPharmacist();
    }

    private List<PharmacyResponse> visible(List<PharmacyResponse> pharmacies) {
        return pharmacies.stream().map(this::visible).toList();
    }
}
