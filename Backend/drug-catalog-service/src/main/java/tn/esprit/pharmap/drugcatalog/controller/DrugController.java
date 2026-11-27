package tn.esprit.pharmap.drugcatalog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmap.drugcatalog.dto.DrugRequest;
import tn.esprit.pharmap.drugcatalog.dto.DrugResponse;
import tn.esprit.pharmap.drugcatalog.dto.EquivalenceRequest;
import tn.esprit.pharmap.drugcatalog.service.DrugService;

import java.util.List;

/**
 * Drug Controller implementing the exact API contract from Pharmap Validation 1 (Slide 13).
 */
@RestController
@RequestMapping("/api/drugs")
@RequiredArgsConstructor
@Tag(name = "Drug Catalog", description = "Endpoints for drugs, generic equivalents, and market withdrawal")
public class DrugController {

    private final DrugService drugService;

    @GetMapping
    @Operation(summary = "List or search drugs by keyword and/or category")
    public ResponseEntity<List<DrugResponse>> getDrugs(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long category) {
        return ResponseEntity.ok(drugService.search(search, category));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get drug details by ID")
    public ResponseEntity<DrugResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(drugService.findById(id));
    }

    @GetMapping("/{id}/equivalents")
    @Operation(summary = "Get generic equivalents for a given drug")
    public ResponseEntity<List<DrugResponse>> getEquivalents(@PathVariable Long id) {
        return ResponseEntity.ok(drugService.findEquivalents(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new drug in the catalog")
    public ResponseEntity<DrugResponse> create(@Valid @RequestBody DrugRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(drugService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing drug")
    public ResponseEntity<DrugResponse> update(@PathVariable Long id,
                                               @Valid @RequestBody DrugRequest request) {
        return ResponseEntity.ok(drugService.update(id, request));
    }

    @PatchMapping("/{id}/withdraw")
    @Operation(summary = "Withdraw a drug from the market and emit drug.withdrawn event")
    public ResponseEntity<DrugResponse> withdraw(@PathVariable Long id) {
        return ResponseEntity.ok(drugService.withdraw(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a drug from the catalog")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        drugService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/equivalents")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Declare a generic equivalence relationship between two drugs")
    public ResponseEntity<Void> addEquivalence(@PathVariable Long id,
                                               @Valid @RequestBody EquivalenceRequest request) {
        drugService.addEquivalence(id, request.equivalentDrugId());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
