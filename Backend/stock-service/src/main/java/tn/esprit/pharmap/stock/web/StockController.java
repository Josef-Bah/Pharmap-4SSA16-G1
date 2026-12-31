package tn.esprit.pharmap.stock.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.pharmap.stock.domain.StockLevel;
import tn.esprit.pharmap.stock.service.StockService;
import tn.esprit.pharmap.stock.web.dto.StockDtos.AvailabilityCheckRequest;
import tn.esprit.pharmap.stock.web.dto.StockDtos.AvailabilityCheckResponse;
import tn.esprit.pharmap.stock.service.StockService.HoldCommand;
import tn.esprit.pharmap.stock.web.dto.StockDtos.HoldRequest;
import tn.esprit.pharmap.stock.web.dto.StockDtos.HoldResponse;
import tn.esprit.pharmap.stock.web.dto.StockDtos.MovementResponse;
import tn.esprit.pharmap.stock.web.dto.StockDtos.ReservationRef;
import tn.esprit.pharmap.stock.web.dto.StockDtos.StockItemResponse;
import tn.esprit.pharmap.stock.web.dto.StockDtos.SummaryResponse;
import tn.esprit.pharmap.stock.web.dto.StockDtos.UpdateStockRequest;

import java.util.List;

@RestController
@RequestMapping("/api/stocks")
@Tag(name = "Stock", description = "Disponibilité des médicaments par pharmacie, blocages et mouvements")
@SecurityRequirement(name = "keycloak")
public class StockController {

    private final StockService stock;

    public StockController(StockService stock) {
        this.stock = stock;
    }

    @GetMapping
    @Operation(summary = "Pharmacies ayant un médicament en stock",
            description = "Triées par disponibilité décroissante. Par défaut, au moins 1 unité réservable.")
    public List<StockItemResponse> findAvailable(@RequestParam long drugId,
                                                 @RequestParam(defaultValue = "1") int minQuantity) {
        return stock.findAvailable(drugId, minQuantity).stream().map(StockItemResponse::from).toList();
    }

    @PostMapping("/check-availability")
    @Operation(summary = "Vérifier une demande d'achat sans réserver",
            description = "Valide pharmacie et médicament auprès de leurs services, puis compare la quantité demandée au stock réellement disponible.")
    @ApiResponse(responseCode = "200", description = "Disponibilité calculée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Pharmacie ou médicament inconnu")
    @ApiResponse(responseCode = "503", description = "Service dépendant indisponible")
    public AvailabilityCheckResponse checkAvailability(@Valid @RequestBody AvailabilityCheckRequest request) {
        return AvailabilityCheckResponse.from(
                stock.checkAvailability(request.pharmacyId(), request.drugId(), request.quantity()));
    }

    @GetMapping("/pharmacy/{pharmacyId}")
    @PreAuthorize("@stockAccess.canManagePharmacy(authentication, #pharmacyId)")
    @Operation(summary = "Stock d'une pharmacie", description = "Filtre optionnel par niveau : OUT_OF_STOCK, LOW ou AVAILABLE.")
    public List<StockItemResponse> byPharmacy(@PathVariable long pharmacyId,
                                              @RequestParam(required = false) StockLevel level) {
        return stock.findByPharmacy(pharmacyId, level).stream().map(StockItemResponse::from).toList();
    }

    @GetMapping("/pharmacy/{pharmacyId}/summary")
    @PreAuthorize("@stockAccess.canManagePharmacy(authentication, #pharmacyId)")
    @Operation(summary = "Tableau de bord du stock d'une pharmacie",
            description = "Totaux d'unités, ruptures, stocks bas et les articles qui demandent une action.")
    public SummaryResponse summary(@PathVariable long pharmacyId) {
        return SummaryResponse.from(stock.summarize(pharmacyId));
    }

    @PutMapping("/{pharmacyId}/{drugId}")
    @PreAuthorize("@stockAccess.canManagePharmacy(authentication, #pharmacyId)")
    @Operation(summary = "Fixer la quantité d'un médicament dans une pharmacie",
            description = "Crée l'article si besoin. Vérifie pharmacie et médicament auprès de leurs services (OpenFeign).")
    @ApiResponse(responseCode = "200", description = "Stock mis à jour")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Pharmacie ou médicament inconnu")
    @ApiResponse(responseCode = "409", description = "Quantité inférieure aux unités déjà réservées")
    @ApiResponse(responseCode = "503", description = "Service dépendant indisponible")
    public StockItemResponse update(@PathVariable long pharmacyId, @PathVariable long drugId,
                                    @Valid @RequestBody UpdateStockRequest request) {
        return StockItemResponse.from(
                stock.updateStock(pharmacyId, drugId, request.quantity(), request.lowStockThreshold()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un article sans historique ni réservation")
    @ApiResponse(responseCode = "204", description = "Article supprimé")
    @ApiResponse(responseCode = "404", description = "Article introuvable")
    @ApiResponse(responseCode = "409", description = "L'article a un historique ou une réservation")
    public void delete(@PathVariable long id) {
        stock.deleteStock(id);
    }

    @PostMapping("/hold")
    @Operation(summary = "Bloquer des unités pour une réservation",
            description = "Idempotent sur reservationId : rejouer la requête renvoie le même blocage (replayed=true).")
    @ApiResponse(responseCode = "200", description = "Unités bloquées")
    @ApiResponse(responseCode = "404", description = "Aucun stock pour ce médicament dans cette pharmacie")
    @ApiResponse(responseCode = "409", description = "Stock insuffisant ou blocage déjà clos")
    public HoldResponse hold(@Valid @RequestBody HoldRequest request) {
        return HoldResponse.from(stock.hold(new HoldCommand(request.reservationId(), request.pharmacyId(),
                request.drugId(), request.quantity(), request.ttlMinutes())));
    }

    @PostMapping("/release")
    @Operation(summary = "Libérer un blocage (réservation annulée)", description = "Idempotent.")
    @ApiResponse(responseCode = "404", description = "Aucun blocage pour cette réservation")
    @ApiResponse(responseCode = "409", description = "Réservation déjà retirée")
    public HoldResponse release(@Valid @RequestBody ReservationRef request) {
        return HoldResponse.from(stock.release(request.reservationId()));
    }

    @PostMapping("/confirm")
    @PreAuthorize("@stockAccess.canConfirm(authentication, #request.reservationId())")
    @Operation(summary = "Confirmer le retrait en pharmacie",
            description = "Les unités sortent définitivement du stock. Idempotent.")
    @ApiResponse(responseCode = "404", description = "Aucun blocage pour cette réservation")
    @ApiResponse(responseCode = "409", description = "Blocage déjà libéré ou expiré")
    public HoldResponse confirm(@Valid @RequestBody ReservationRef request) {
        return HoldResponse.from(stock.confirm(request.reservationId()));
    }

    @GetMapping("/{id}/movements")
    @PreAuthorize("@stockAccess.canManageItem(authentication, #id)")
    @Operation(summary = "Historique des mouvements d'un article", description = "Du plus récent au plus ancien, 200 lignes au maximum.")
    @ApiResponse(responseCode = "404", description = "Article introuvable")
    public List<MovementResponse> movements(@PathVariable long id, @RequestParam(defaultValue = "50") int limit) {
        return stock.movements(id, limit).stream().map(MovementResponse::from).toList();
    }
}
