package tn.esprit.pharmap.drugcatalog.web;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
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
import tn.esprit.pharmap.drugcatalog.domain.Drug;
import tn.esprit.pharmap.drugcatalog.repository.DrugRepository;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/drugs")
public class DrugCatalogController {

    private final DrugRepository drugs;

    public DrugCatalogController(DrugRepository drugs) {
        this.drugs = drugs;
    }

    @GetMapping
    @Operation(summary = "Rechercher des médicaments")
    public List<DrugResponse> search(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category) {
        Long categoryId = parseCategory(category);
        return drugs.search(search == null || search.isBlank() ? null : search.trim(), categoryId)
                .stream().map(DrugResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un médicament par ID")
    public DrugResponse get(@PathVariable long id) {
        return drugs.findById(id).map(DrugResponse::from)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Médicament " + id + " introuvable"));
    }

    @PostMapping
    @Operation(summary = "Créer un médicament")
    public ResponseEntity<DrugResponse> create(@Valid @RequestBody DrugRequest request) {
        Drug saved = drugs.save(request.toEntity());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(DrugResponse.from(saved));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un médicament")
    public DrugResponse update(@PathVariable long id, @Valid @RequestBody DrugRequest request) {
        Drug drug = drugs.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Médicament " + id + " introuvable"));
        drug.update(request.brandName(), request.dci(), request.form(), request.dosage(), request.laboratory(),
                request.requiresPrescription(), request.price(), request.status(), request.categoryId());
        return DrugResponse.from(drugs.save(drug));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer un médicament")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        if (!drugs.existsById(id)) {
            throw new ResponseStatusException(NOT_FOUND, "Médicament " + id + " introuvable");
        }
        drugs.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Long parseCategory(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(category);
        } catch (NumberFormatException invalidCategory) {
            throw new ResponseStatusException(BAD_REQUEST, "category doit être un identifiant numérique");
        }
    }

    public record DrugRequest(
            @NotBlank String brandName,
            @NotBlank String dci,
            @NotBlank String form,
            @NotBlank String dosage,
            String laboratory,
            @NotNull Boolean requiresPrescription,
            @NotNull @PositiveOrZero BigDecimal price,
            @Pattern(regexp = "AVAILABLE|WITHDRAWN") String status,
            @Positive Long categoryId) {
        Drug toEntity() {
            return new Drug(brandName, dci, form, dosage, laboratory, requiresPrescription, price, status,
                    categoryId);
        }
    }

    public record DrugResponse(Long id, String brandName, String dci, String form, String dosage,
                               String laboratory, boolean requiresPrescription, BigDecimal price,
                               String status, Long categoryId) {
        static DrugResponse from(Drug drug) {
            return new DrugResponse(drug.getId(), drug.getBrandName(), drug.getDci(), drug.getForm(),
                    drug.getDosage(), drug.getLaboratory(), drug.isRequiresPrescription(), drug.getPrice(),
                    drug.getStatus(), drug.getCategoryId());
        }
    }
}
