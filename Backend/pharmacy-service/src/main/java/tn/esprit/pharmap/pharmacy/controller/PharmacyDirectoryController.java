package tn.esprit.pharmap.pharmacy.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmap.pharmacy.dto.PharmacyRequest;
import tn.esprit.pharmap.pharmacy.dto.PharmacyResponse;
import tn.esprit.pharmap.pharmacy.service.PharmacyDirectoryService;

import java.util.List;

@RestController
@RequestMapping("/api/pharmacies")
@RequiredArgsConstructor
@Tag(name = "Pharmacy Directory", description = "Active pharmacy locations")
public class PharmacyDirectoryController {

    private final PharmacyDirectoryService pharmacyDirectoryService;

    @GetMapping
    @Operation(summary = "List active pharmacies, optionally filtered by city")
    public ResponseEntity<List<PharmacyResponse>> findActive(
            @RequestParam(required = false) String city) {
        return ResponseEntity.ok(pharmacyDirectoryService.findActive(city));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get pharmacy details by identifier")
    public ResponseEntity<PharmacyResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(pharmacyDirectoryService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Register a pharmacy in the directory")
    public ResponseEntity<PharmacyResponse> create(@Valid @RequestBody PharmacyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pharmacyDirectoryService.create(request));
    }
}
