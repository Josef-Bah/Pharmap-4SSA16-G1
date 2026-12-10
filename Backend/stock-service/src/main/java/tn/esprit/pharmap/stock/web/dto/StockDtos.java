package tn.esprit.pharmap.stock.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import tn.esprit.pharmap.stock.domain.HoldStatus;
import tn.esprit.pharmap.stock.domain.MovementType;
import tn.esprit.pharmap.stock.domain.StockItem;
import tn.esprit.pharmap.stock.domain.StockLevel;
import tn.esprit.pharmap.stock.domain.StockMovement;
import tn.esprit.pharmap.stock.service.StockService;

import java.time.Instant;
import java.util.List;

/** Contrats JSON de l'API (entrées validées, sorties sans exposer les entités JPA). */
public final class StockDtos {

    private StockDtos() {
    }

    @Schema(description = "Stock d'un médicament dans une pharmacie")
    public record StockItemResponse(Long id, Long pharmacyId, Long drugId, int quantity, int reservedQuantity,
                                    int available, int lowStockThreshold, StockLevel level, Instant lastUpdated) {
        public static StockItemResponse from(StockItem item) {
            return new StockItemResponse(item.getId(), item.getPharmacyId(), item.getDrugId(), item.getQuantity(),
                    item.getReservedQuantity(), item.available(), item.getLowStockThreshold(), item.level(),
                    item.getLastUpdated());
        }
    }

    @Schema(description = "Nouvelle quantité physique d'un médicament dans une pharmacie")
    public record UpdateStockRequest(
            @NotNull(message = "quantity est obligatoire") @Min(value = 0, message = "quantity doit être >= 0") Integer quantity,
            @Min(value = 0, message = "lowStockThreshold doit être >= 0") Integer lowStockThreshold) {
    }

    @Schema(description = "Demande de blocage de stock pour une réservation (idempotente sur reservationId)")
    public record HoldRequest(
            @NotNull(message = "reservationId est obligatoire") @Positive Long reservationId,
            @NotNull(message = "pharmacyId est obligatoire") @Positive Long pharmacyId,
            @NotNull(message = "drugId est obligatoire") @Positive Long drugId,
            @NotNull(message = "quantity est obligatoire") @Min(value = 1, message = "quantity doit être >= 1") Integer quantity,
            @Min(value = 1, message = "ttlMinutes doit être >= 1") @Max(value = 1440, message = "ttlMinutes doit être <= 1440") Integer ttlMinutes) {
    }

    @Schema(description = "Référence à une réservation (libération ou confirmation de retrait)")
    public record ReservationRef(@NotNull(message = "reservationId est obligatoire") @Positive Long reservationId) {
    }

    @Schema(description = "État d'un blocage de stock")
    public record HoldResponse(Long reservationId, HoldStatus status, Long pharmacyId, Long drugId, int quantity,
                               Instant expiresAt, Instant resolvedAt, boolean replayed, int availableAfter) {
        public static HoldResponse from(StockService.HoldResult result) {
            return new HoldResponse(result.hold().getReservationId(), result.hold().getStatus(),
                    result.item().getPharmacyId(), result.item().getDrugId(), result.hold().getQuantity(),
                    result.hold().getExpiresAt(), result.hold().getResolvedAt(), result.replayed(),
                    result.item().available());
        }
    }

    @Schema(description = "Ligne du journal des mouvements")
    public record MovementResponse(Long id, MovementType type, int quantity, Long reservationId, String note,
                                   Instant createdAt) {
        public static MovementResponse from(StockMovement m) {
            return new MovementResponse(m.getId(), m.getType(), m.getQuantity(), m.getReservationId(), m.getNote(),
                    m.getCreatedAt());
        }
    }

    @Schema(description = "Tableau de bord du stock d'une pharmacie")
    public record SummaryResponse(long pharmacyId, int references, long totalUnits, long reservedUnits,
                                  long availableUnits, int outOfStock, int lowStock,
                                  List<StockItemResponse> needsAttention) {
        public static SummaryResponse from(StockService.StockSummary s) {
            return new SummaryResponse(s.pharmacyId(), s.references(), s.totalUnits(), s.reservedUnits(),
                    s.availableUnits(), s.outOfStock(), s.lowStock(),
                    s.needsAttention().stream().map(StockItemResponse::from).toList());
        }
    }

    @Schema(description = "Vérification de disponibilité d'un médicament dans une pharmacie")
    public record AvailabilityCheckRequest(
            @NotNull(message = "pharmacyId est obligatoire") @Positive(message = "pharmacyId doit être positif") Long pharmacyId,
            @NotNull(message = "drugId est obligatoire") @Positive(message = "drugId doit être positif") Long drugId,
            @NotNull(message = "quantity est obligatoire") @Min(value = 1, message = "quantity doit être >= 1") Integer quantity) {
    }

    @Schema(description = "Décision de disponibilité sans blocage de stock")
    public record AvailabilityCheckResponse(long pharmacyId, long drugId, int requestedQuantity,
                                            int availableQuantity, boolean sufficient) {
        public static AvailabilityCheckResponse from(StockService.AvailabilityCheck check) {
            return new AvailabilityCheckResponse(check.pharmacyId(), check.drugId(), check.requestedQuantity(),
                    check.availableQuantity(), check.sufficient());
        }
    }
}
