package tn.esprit.pharmap.prescription.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Trace l'imputation d'une réservation (reservation-service) sur une ligne d'ordonnance.
 * La contrainte d'unicité sur {@code reservationId} rend le traitement des événements idempotent :
 * un message RabbitMQ rejoué n'est jamais compté deux fois.
 */
@Entity
@Table(name = "reservation_allocation",
        uniqueConstraints = @UniqueConstraint(name = "uk_allocation_reservation", columnNames = "reservation_id"))
public class ReservationAllocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_id", nullable = false)
    private long reservationId;

    @Column(nullable = false)
    private long prescriptionId;

    @Column(nullable = false)
    private long drugId;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private Instant allocatedAt;

    protected ReservationAllocation() {
        // requis par JPA
    }

    public ReservationAllocation(long reservationId, long prescriptionId, long drugId, int quantity, Instant allocatedAt) {
        this.reservationId = reservationId;
        this.prescriptionId = prescriptionId;
        this.drugId = drugId;
        this.quantity = quantity;
        this.allocatedAt = allocatedAt;
    }

    public Long getId() {
        return id;
    }

    public long getReservationId() {
        return reservationId;
    }

    public long getPrescriptionId() {
        return prescriptionId;
    }

    public long getDrugId() {
        return drugId;
    }

    public int getQuantity() {
        return quantity;
    }

    public Instant getAllocatedAt() {
        return allocatedAt;
    }
}
