package tn.esprit.pharmap.candidat.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.pharmap.candidat.domain.Candidate;
import tn.esprit.pharmap.candidat.domain.CandidateAddress;
import tn.esprit.pharmap.candidat.repository.CandidateRepository;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/mic1/candidates")
@Tag(name = "Candidates", description = "Gestion des candidats")
public class CandidateController {

    private final CandidateRepository candidates;

    public CandidateController(CandidateRepository candidates) {
        this.candidates = candidates;
    }

    @GetMapping
    @Operation(summary = "Lister les candidats")
    public List<CandidateResponse> list() {
        return candidates.findAll().stream().map(CandidateResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtenir un candidat par identifiant")
    public CandidateResponse get(@PathVariable long id) {
        return CandidateResponse.from(find(id));
    }

    @PostMapping
    @Operation(summary = "Créer un candidat")
    public ResponseEntity<CandidateResponse> create(@Valid @RequestBody CandidateRequest request) {
        if (candidates.existsByEmailIgnoreCase(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette adresse e-mail est déjà utilisée");
        }
        Candidate saved = candidates.save(new Candidate(request.firstname(), request.lastname(), request.email(),
                toAddress(request.address())));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(CandidateResponse.from(saved));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un candidat")
    public CandidateResponse update(@PathVariable long id, @Valid @RequestBody CandidateRequest request) {
        Candidate candidate = find(id);
        if (candidates.existsByEmailIgnoreCaseAndIdNot(request.email(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette adresse e-mail est déjà utilisée");
        }
        candidate.update(request.firstname(), request.lastname(), request.email(), toAddress(request.address()));
        return CandidateResponse.from(candidates.save(candidate));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer un candidat")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        candidates.delete(find(id));
        return ResponseEntity.noContent().build();
    }

    private Candidate find(long id) {
        return candidates.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidat introuvable"));
    }

    private CandidateAddress toAddress(AddressRequest address) {
        return new CandidateAddress(address.street(), address.city(), address.postalCode(), address.country());
    }

    public record CandidateRequest(
            @NotBlank @Size(max = 100) String firstname,
            @NotBlank @Size(max = 100) String lastname,
            @NotBlank @Email @Size(max = 254) String email,
            @NotNull @Valid AddressRequest address) {
    }

    public record AddressRequest(
            @NotBlank @Size(max = 200) String street,
            @NotBlank @Size(max = 100) String city,
            @NotBlank @Size(max = 20) String postalCode,
            @NotBlank @Size(max = 100) String country) {
    }

    public record CandidateResponse(Long id, String firstname, String lastname, String email, AddressResponse address) {
        static CandidateResponse from(Candidate candidate) {
            CandidateAddress address = candidate.getAddress();
            return new CandidateResponse(candidate.getId(), candidate.getFirstname(), candidate.getLastname(),
                    candidate.getEmail(), address == null ? null : new AddressResponse(
                    address.getStreet(), address.getCity(), address.getPostalCode(), address.getCountry()));
        }
    }

    public record AddressResponse(String street, String city, String postalCode, String country) {
    }
}
