package tn.esprit.pharmap.reservation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(name = "reservation_stock_holds", uniqueConstraints = {
	@UniqueConstraint(name = "uk_reservation_stock_hold_reservation", columnNames = "reservation_id")
})
public class ReservationStockHold {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "reservation_id", nullable = false)
	private Reservation reservation;

	@Column(nullable = false)
	private Long pharmacyId;

	@Column(nullable = false)
	private Long drugId;

	@Column(nullable = false)
	private Integer quantity;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private StockHoldStatus status;

	@Column(nullable = false)
	private Instant heldAt;

	private Instant releasedAt;

	protected ReservationStockHold() {
	}

	public ReservationStockHold(Reservation reservation) {
		this.reservation = reservation;
		this.pharmacyId = reservation.getPharmacyId();
		this.drugId = reservation.getDrugId();
		this.quantity = reservation.getQuantity();
		this.status = StockHoldStatus.HELD;
		this.heldAt = Instant.now();
	}

	public Long getId() { return id; }
	public Reservation getReservation() { return reservation; }
	public StockHoldStatus getStatus() { return status; }

	public void release() {
		this.status = StockHoldStatus.RELEASED;
		this.releasedAt = Instant.now();
	}
}
