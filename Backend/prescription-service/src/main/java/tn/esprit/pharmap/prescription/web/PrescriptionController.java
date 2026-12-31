package tn.esprit.pharmap.prescription.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.pharmap.prescription.domain.PrescriptionStatus;
import tn.esprit.pharmap.prescription.security.PrescriptionAccess;
import tn.esprit.pharmap.prescription.service.PrescriptionInsightsService;
import tn.esprit.pharmap.prescription.service.PrescriptionService;
import tn.esprit.pharmap.prescription.web.dto.PrescriptionDtos.CreatePrescriptionRequest;
import tn.esprit.pharmap.prescription.web.dto.PrescriptionDtos.PrescriptionResponse;
import tn.esprit.pharmap.prescription.web.dto.PrescriptionDtos.RejectRequest;
import tn.esprit.pharmap.prescription.web.error.ApiError;

import java.net.URI;
import java.util.List;

/**
 * API des ordonnances. L'utilisateur est celui du jeton Keycloak : le patient est identifié par le claim
 * {@code sub}, jamais par une valeur envoyée par le client. Les rôles sont vérifiés dans SecurityConfig,
 * l'appartenance de l'ordonnance dans {@link PrescriptionAccess}.
 */
@RestController
@RequestMapping("/api/prescriptions")
@Tag(name = "Ordonnances", description = "Dépôt, validation et exploitation des ordonnances (MS4 · Mohamed Dhia Rached)")
public class PrescriptionController {

    private final PrescriptionService service;
    private final PrescriptionInsightsService insights;
    private final PrescriptionAccess access;

    public PrescriptionController(PrescriptionService service, PrescriptionInsightsService insights,
                                  PrescriptionAccess access) {
        this.service = service;
        this.insights = insights;
        this.access = access;
    }

    // ------------------------------------------------------------------ CRUD et cycle de vie

    @Operation(summary = "Déposer une ordonnance",
            description = "Synchrone (2 services) : la pharmacie est vérifiée auprès de pharmacy-service et chaque médicament "
                    + "auprès de drug-catalog-service. Publie prescription.submitted.")
    @ApiResponse(responseCode = "201", description = "Ordonnance déposée (PENDING)")
    @ApiResponse(responseCode = "400", description = "Données invalides (dates, doublon, ligne manquante)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Pharmacie ou médicament introuvable", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Médicament retiré du marché", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "503", description = "pharmacy-service ou drug-catalog-service indisponible", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PostMapping
    public ResponseEntity<PrescriptionResponse> deposit(
            @Parameter(hidden = true) JwtAuthenticationToken caller,
            @Valid @RequestBody CreatePrescriptionRequest request) {
        PrescriptionResponse body = PrescriptionResponse.from(service.deposit(request.toCommand(caller.getToken().getSubject())));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(body.id()).toUri();
        return ResponseEntity.created(location).body(body);
    }

    @Operation(summary = "Mes ordonnances", description = "Les plus récentes d'abord.")
    @GetMapping("/me")
    public List<PrescriptionResponse> mine(@Parameter(hidden = true) JwtAuthenticationToken caller) {
        return service.mine(caller.getToken().getSubject()).stream().map(PrescriptionResponse::from).toList();
    }

    @Operation(summary = "Ordonnances reçues par une pharmacie", description = "Filtrable par statut ; les plus anciennes d'abord (file d'attente).")
    @GetMapping("/pharmacy/{pharmacyId}")
    public List<PrescriptionResponse> received(@PathVariable long pharmacyId,
                                               @RequestParam(required = false) PrescriptionStatus status,
                                               @Parameter(hidden = true) JwtAuthenticationToken caller) {
        access.requirePharmacy(pharmacyId, caller);
        return service.received(pharmacyId, status).stream().map(PrescriptionResponse::from).toList();
    }

    @Operation(summary = "Détail d'une ordonnance",
            description = "Visible par son patient, par la pharmacie destinataire et par un administrateur (403 sinon).")
    @ApiResponse(responseCode = "200", description = "Ordonnance")
    @ApiResponse(responseCode = "403", description = "Ordonnance d'un autre patient ou d'une autre pharmacie", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Ordonnance introuvable", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/{id}")
    public PrescriptionResponse get(@PathVariable long id, @Parameter(hidden = true) JwtAuthenticationToken caller) {
        return PrescriptionResponse.from(access.requireRead(id, caller));
    }

    @Operation(summary = "Valider une ordonnance (pharmacien)",
            description = "Seule une ordonnance PENDING non expirée peut l'être. Aucun appel distant. Publie prescription.validated (RabbitMQ).")
    @ApiResponse(responseCode = "200", description = "Ordonnance validée")
    @ApiResponse(responseCode = "404", description = "Ordonnance introuvable", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Ordonnance pas en attente ou expirée", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PatchMapping("/{id}/validate")
    public PrescriptionResponse validate(@PathVariable long id, @Parameter(hidden = true) JwtAuthenticationToken caller) {
        access.requireDecision(id, caller);
        return PrescriptionResponse.from(service.validate(id));
    }

    @Operation(summary = "Rejeter une ordonnance (pharmacien)", description = "Motif obligatoire. Publie prescription.rejected (RabbitMQ).")
    @ApiResponse(responseCode = "200", description = "Ordonnance rejetée")
    @ApiResponse(responseCode = "400", description = "Motif manquant", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Ordonnance introuvable", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Ordonnance pas en attente", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PatchMapping("/{id}/reject")
    public PrescriptionResponse reject(@PathVariable long id, @Valid @RequestBody RejectRequest request,
                                       @Parameter(hidden = true) JwtAuthenticationToken caller) {
        access.requireDecision(id, caller);
        return PrescriptionResponse.from(service.reject(id, request.reason()));
    }

    @Operation(summary = "Retirer une ordonnance (patient)", description = "Refusé (409) si elle couvre déjà une réservation.")
    @ApiResponse(responseCode = "204", description = "Ordonnance supprimée")
    @ApiResponse(responseCode = "403", description = "Ordonnance d'un autre patient ou d'une autre pharmacie", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Ordonnance déjà utilisée", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> withdraw(@PathVariable long id, @Parameter(hidden = true) JwtAuthenticationToken caller) {
        service.withdraw(id, caller.getToken().getSubject());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "L'ordonnance couvre-t-elle ce médicament ? (interne, reservation-service)",
            description = "Vrai si l'ordonnance est VALIDATED, non expirée, et qu'il reste une quantité non réservée.")
    @GetMapping("/{id}/covers")
    public boolean covers(@PathVariable long id, @RequestParam long drugId,
                          @Parameter(hidden = true) JwtAuthenticationToken caller) {
        access.requireRead(id, caller);
        return service.coverage(id, drugId).covered();
    }

    @Operation(summary = "Détail de la couverture d'un médicament", description = "Quantité restante et motif d'un refus.")
    @GetMapping("/{id}/coverage")
    public PrescriptionService.Coverage coverage(@PathVariable long id, @RequestParam long drugId,
                                                 @Parameter(hidden = true) JwtAuthenticationToken caller) {
        access.requireRead(id, caller);
        return service.coverage(id, drugId);
    }

    // ------------------------------------------------------------------ fonctionnalités synchrones (OpenFeign)

    @Operation(summary = "Devis de l'ordonnance (synchrone → drug-catalog-service)",
            description = "Prix actuel × quantité pour chaque ligne, total, et alertes (médicament retiré, en vente libre, prix inconnu).")
    @ApiResponse(responseCode = "200", description = "Devis")
    @ApiResponse(responseCode = "503", description = "drug-catalog-service indisponible", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/{id}/quote")
    public PrescriptionInsightsService.Quote quote(@PathVariable long id,
                                                   @Parameter(hidden = true) JwtAuthenticationToken caller) {
        access.requireRead(id, caller);
        return insights.quote(id, null);
    }

    @Operation(summary = "Génériques moins chers (synchrone → drug-catalog-service)",
            description = "Pour chaque ligne : équivalents commercialisés moins chers (ou de remplacement si le médicament est retiré), "
                    + "triés par économie, et économie maximale sur l'ordonnance.")
    @ApiResponse(responseCode = "200", description = "Suggestions de génériques")
    @ApiResponse(responseCode = "503", description = "drug-catalog-service indisponible", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/{id}/generics")
    public PrescriptionInsightsService.GenericsReport generics(@PathVariable long id,
                                                               @Parameter(hidden = true) JwtAuthenticationToken caller) {
        access.requireRead(id, caller);
        return insights.cheaperGenerics(id, null);
    }

    @Operation(summary = "Où se procurer l'ordonnance ? (synchrone → stock + pharmacy + drug-catalog)",
            description = "Stock de la pharmacie destinataire pour chaque ligne ; pour les lignes manquantes, pharmacies alternatives "
                    + "ayant assez d'unités (nom, ville, téléphone) et conseil.")
    @ApiResponse(responseCode = "200", description = "Disponibilité")
    @ApiResponse(responseCode = "503", description = "stock-service, pharmacy-service ou drug-catalog-service indisponible", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/{id}/availability")
    public PrescriptionInsightsService.Availability availability(@PathVariable long id,
                                                                 @Parameter(hidden = true) JwtAuthenticationToken caller) {
        access.requireRead(id, caller);
        return insights.availability(id, null);
    }
}
