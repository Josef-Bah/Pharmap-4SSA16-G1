package tn.esprit.pharmap.stock.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Stock d'un médicament dans une pharmacie.
 * <p>
 * Les identifiants {@code pharmacyId} et {@code drugId} référencent d'autres microservices
 * (aucune clé étrangère inter-bases). Le champ {@code version} active le verrou optimiste :
 * deux blocages concurrents ne peuvent jamais réserver deux fois la même boîte.
 */
@Entity
@Table(name = "stock_item",
        uniqueConstraints = @UniqueConstraint(name = "uk_stock_pharmacy_drug", columnNames = {"pharmacy_id", "drug_id"}),
        indexes = @Index(name = "idx_stock_drug", columnList = "drug_id"))
@Getter
@Setter
@NoArgsConstructor
public class StockItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pharmacy_id", nullable = false)
    private Long pharmacyId;

    @Column(name = "drug_id", nullable = false)
    private Long drugId;

    /** Unités physiquement présentes en pharmacie. */
    @Column(nullable = false)
    private int quantity;

    /** Unités bloquées par des réservations actives. */
    @Column(name = "reserved_quantity", nullable = false)
    private int reservedQuantity;

    @Column(name = "low_stock_threshold", nullable = false)
    private int lowStockThreshold;

    @Version
    private long version;

    @Column(name = "last_updated", nullable = false)
    private Instant lastUpdated;

    public StockItem(Long pharmacyId, Long drugId, int lowStockThreshold, Instant now) {
        this.pharmacyId = pharmacyId;
        this.drugId = drugId;
        this.lowStockThreshold = lowStockThreshold;
        this.lastUpdated = now;
    }

    /** Unités réellement réservables : présentes moins déjà bloquées. */
    public int available() {
        return quantity - reservedQuantity;
    }

    public StockLevel level() {
        int available = available();
        if (available <= 0) {
            return StockLevel.OUT_OF_STOCK;
        }
        return available <= lowStockThreshold ? StockLevel.LOW : StockLevel.AVAILABLE;
    }
}
