package tn.esprit.pharmap.pharmacy.web;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.pharmap.pharmacy.domain.Pharmacy;
import tn.esprit.pharmap.pharmacy.repository.PharmacyRepository;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/pharmacies")
public class PharmacyController {

    private final PharmacyRepository pharmacies;

    public PharmacyController(PharmacyRepository pharmacies) {
        this.pharmacies = pharmacies;
    }

    @GetMapping
    @Operation(summary = "Lister les pharmacies", description = "Filtre optionnel par ville.")
    public List<PharmacyResponse> listPharmacies(@RequestParam(required = false) String city) {
        List<Pharmacy> result = city == null || city.isBlank()
                ? pharmacies.findAll()
                : pharmacies.findByCityIgnoreCaseOrderByNameAsc(city);
        return result.stream().map(PharmacyResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une pharmacie par ID")
    public PharmacyResponse getPharmacy(@PathVariable long id) {
        return pharmacies.findById(id).map(PharmacyResponse::from)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Pharmacie " + id + " introuvable"));
    }

    @PostMapping
    @Operation(summary = "Créer une pharmacie")
    public ResponseEntity<PharmacyResponse> createPharmacy(@Valid @RequestBody PharmacyRequest request) {
        Pharmacy saved = pharmacies.save(request.toEntity());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(PharmacyResponse.from(saved));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une pharmacie")
    public PharmacyResponse updatePharmacy(@PathVariable long id, @Valid @RequestBody PharmacyRequest request) {
        Pharmacy pharmacy = pharmacies.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Pharmacie " + id + " introuvable"));
        pharmacy.update(request.name(), request.address(), request.city(), request.latitude(), request.longitude(),
                request.phone(), request.licenseNumber(), request.pharmacistKeycloakId());
        return PharmacyResponse.from(pharmacies.save(pharmacy));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une pharmacie")
    public ResponseEntity<Void> deletePharmacy(@PathVariable long id) {
        if (!pharmacies.existsById(id)) {
            throw new ResponseStatusException(NOT_FOUND, "Pharmacie " + id + " introuvable");
        }
        pharmacies.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    public record PharmacyRequest(
            @NotBlank String name,
            @NotBlank String address,
            @NotBlank String city,
            @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
            String phone,
            String licenseNumber,
            String pharmacistKeycloakId) {
        Pharmacy toEntity() {
            return new Pharmacy(name, address, city, latitude, longitude, phone, licenseNumber,
                    pharmacistKeycloakId);
        }
    }

    public record PharmacyResponse(Long id, String name, String address, String city, Double latitude, Double longitude,
                                   String phone, String licenseNumber, String pharmacistKeycloakId) {
        static PharmacyResponse from(Pharmacy pharmacy) {
            return new PharmacyResponse(pharmacy.getId(), pharmacy.getName(), pharmacy.getAddress(),
                    pharmacy.getCity(), pharmacy.getLatitude(), pharmacy.getLongitude(), pharmacy.getPhone(),
                    pharmacy.getLicenseNumber(), pharmacy.getPharmacistKeycloakId());
        }
    }
}
