package tn.esprit.pharmap.candidature.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmap.candidature.domain.Application;
import tn.esprit.pharmap.candidature.domain.ApplicationStatus;
import tn.esprit.pharmap.candidature.service.CandidatureService;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.ApplicationRequest;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.ApplicationResponse;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.ApplicationUpdateRequest;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.DecisionRequest;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/mic3/candidature/applications")
@Tag(name = "Candidature", description = "Déposer une candidature, décider (accepter/refuser), consulter")
public class CandidatureController {

    private final CandidatureService candidatures;

    public CandidatureController(CandidatureService candidatures) {
        this.candidatures = candidatures;
    }

    /** Liste toutes les candidatures. Filtres optionnels combinables : candidat, offre, statut. */
    @GetMapping
    @Operation(summary = "Lister les candidatures",
            description = "Filtres optionnels sur candidat, offre et statut (PENDING, ACCEPTED, REJECTED).")
    public List<ApplicationResponse> list(
            @Parameter(description = "Filtrer par candidat") @RequestParam(required = false) Long candidateId,
            @Parameter(description = "Filtrer par offre d'emploi") @RequestParam(required = false) Long jobId,
            @Parameter(description = "Filtrer par statut") @RequestParam(required = false) ApplicationStatus status) {
        return candidatures.findByFilters(candidateId, jobId, status).stream()
                .map(ApplicationResponse::from).toList();
    }

    /** Détail d'une candidature par son identifiant (404 si inconnue). */
    @GetMapping("/{id}")
    @Operation(summary = "Détail d'une candidature")
    @ApiResponse(responseCode = "200", description = "Candidature trouvée")
    @ApiResponse(responseCode = "404", description = "Candidature introuvable")
    @ApiResponse(responseCode = "502", description = "Réponse distante invalide")
    @ApiResponse(responseCode = "503", description = "Service candidat ou emploi indisponible")
    public ApplicationResponse get(@PathVariable long id) {
        return candidatures.findDetailedById(id);
    }

    /** Dépose une candidature (201 si créée, 404 si candidat ou offre inconnu, 409 si déjà postulé). */
    @PostMapping
    @Operation(summary = "Déposer une candidature",
            description = "Vérifie que le candidat et l'offre existent via OpenFeign avant d'enregistrer.")
    @ApiResponse(responseCode = "201", description = "Candidature créée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Candidat ou offre d'emploi introuvable")
    @ApiResponse(responseCode = "409", description = "Candidature déjà existante pour ce candidat sur cette offre")
    @ApiResponse(responseCode = "502", description = "Réponse distante invalide")
    @ApiResponse(responseCode = "503", description = "Service candidat ou emploi indisponible")
    public ResponseEntity<ApplicationResponse> create(@Valid @RequestBody ApplicationRequest request) {
        Application application = candidatures.apply(request);
        URI location = URI.create("/mic3/candidature/applications/" + application.getId());
        return ResponseEntity.created(location).body(ApplicationResponse.from(application));
    }

    /** Modifie la motivation et, si elle est fournie, la date de candidature. */
    @PutMapping("/{id}")
    @Operation(summary = "Modifier une candidature")
    @ApiResponse(responseCode = "200", description = "Candidature modifiée")
    @ApiResponse(responseCode = "400", description = "Données invalides ou date future")
    @ApiResponse(responseCode = "404", description = "Candidature introuvable")
    public ApplicationResponse update(@PathVariable long id,
                                      @Valid @RequestBody ApplicationUpdateRequest request) {
        return ApplicationResponse.from(candidatures.update(id, request));
    }

    /** Accepte ou refuse une candidature en attente (409 si déjà traitée, 400 si décision invalide). */
    @PutMapping("/{id}/decision")
    @Operation(summary = "Décider d'une candidature", description = "Accepter ou refuser. Seule une candidature en attente peut être traitée.")
    @ApiResponse(responseCode = "200", description = "Décision enregistrée")
    @ApiResponse(responseCode = "400", description = "Décision invalide")
    @ApiResponse(responseCode = "404", description = "Candidature introuvable")
    @ApiResponse(responseCode = "409", description = "Candidature déjà acceptée ou refusée")
    public ApplicationResponse decide(@PathVariable long id, @Valid @RequestBody DecisionRequest request) {
        return ApplicationResponse.from(candidatures.decide(id, request));
    }

    /** Supprime une candidature uniquement si elle est encore en attente (409 sinon). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une candidature",
            description = "Seule une candidature en attente peut être supprimée.")
    @ApiResponse(responseCode = "204", description = "Candidature supprimée")
    @ApiResponse(responseCode = "404", description = "Candidature introuvable")
    @ApiResponse(responseCode = "409", description = "Candidature déjà traitée")
    public void delete(@PathVariable long id) {
        candidatures.delete(id);
    }
}
