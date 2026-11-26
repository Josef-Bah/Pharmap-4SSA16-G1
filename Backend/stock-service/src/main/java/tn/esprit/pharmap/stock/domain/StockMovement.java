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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Ligne du journal d'audit d'un article en stock. */
@Entity
@Table(name = "stock_movement", indexes = @Index(name = "idx_movement_item", columnList = "stock_item_id"))
@Getter
@Setter
@NoArgsConstructor
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "stock_item_id", nullable = false)
    private Long stockItemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MovementType type;

    /** Toujours positive : le sens est porté par {@link #type}. */
    @Column(nullable = false)
    private int quantity;

    @Column(name = "reservation_id")
    private Long reservationId;

    @Column(length = 200)
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public StockMovement(Long stockItemId, MovementType type, int quantity, Long reservationId, String note, Instant createdAt) {
        this.stockItemId = stockItemId;
        this.type = type;
        this.quantity = quantity;
        this.reservationId = reservationId;
        this.note = note;
        this.createdAt = createdAt;
    }
}
