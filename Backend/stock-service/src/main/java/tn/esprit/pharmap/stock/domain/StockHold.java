package tn.esprit.pharmap.stock.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Blocage de stock rattaché à une réservation.
 * <p>
 * La contrainte d'unicité sur {@code reservationId} rend l'opération {@code hold} idempotente :
 * rejouer la même requête ne bloque jamais deux fois les mêmes unités.
 */
@Entity
@Table(name = "stock_hold",
        uniqueConstraints = @UniqueConstraint(name = "uk_hold_reservation", columnNames = "reservation_id"),
        indexes = @Index(name = "idx_hold_status_expiry", columnList = "status, expires_at"))
@Getter
@Setter
@NoArgsConstructor
public class StockHold {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_id", nullable = false)
    private Long reservationId;

    @Column(name = "stock_item_id", nullable = false)
    private Long stockItemId;

    @Column(nullable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private HoldStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    public StockHold(Long reservationId, Long stockItemId, int quantity, Instant createdAt, Instant expiresAt) {
        this.reservationId = reservationId;
        this.stockItemId = stockItemId;
        this.quantity = quantity;
        this.status = HoldStatus.ACTIVE;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }
}
