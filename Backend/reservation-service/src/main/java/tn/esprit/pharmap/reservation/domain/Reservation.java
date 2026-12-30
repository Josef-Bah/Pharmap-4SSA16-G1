package tn.esprit.pharmap.reservation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.persistence.OneToOne;
import jakarta.persistence.CascadeType;
import jakarta.persistence.FetchType;

import java.time.Instant;

@Entity
@Table(name = "reservations")
public class Reservation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String patientKeycloakId;

	@Column(nullable = false)
	private Long pharmacyId;

	@Column(nullable = false)
	private Long drugId;

	@Column(nullable = false)
	private Integer quantity;

	private Long prescriptionId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private ReservationStatus status;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant expiresAt;

	@Version
	private long version;

	@OneToOne(mappedBy = "reservation", cascade = CascadeType.ALL,
		orphanRemoval = true, fetch = FetchType.LAZY)
	private ReservationStockHold stockHold;

	protected Reservation() {
	}

	public Reservation(String patientKeycloakId, Long pharmacyId, Long drugId, Integer quantity,
					   Long prescriptionId, Instant createdAt, Instant expiresAt) {
		this.patientKeycloakId = patientKeycloakId;
		this.pharmacyId = pharmacyId;
		this.drugId = drugId;
		this.quantity = quantity;
		this.prescriptionId = prescriptionId;
		this.status = ReservationStatus.PENDING;
		this.createdAt = createdAt;
		this.expiresAt = expiresAt;
	}

	public Long getId() { return id; }
	public String getPatientKeycloakId() { return patientKeycloakId; }
	public Long getPharmacyId() { return pharmacyId; }
	public Long getDrugId() { return drugId; }
	public Integer getQuantity() { return quantity; }
	public Long getPrescriptionId() { return prescriptionId; }
	public ReservationStatus getStatus() { return status; }
	public Instant getCreatedAt() { return createdAt; }
	public Instant getExpiresAt() { return expiresAt; }
	public long getVersion() { return version; }

	public void setStatus(ReservationStatus status) {
		this.status = status;
	}

	public void update(Long pharmacyId, Long drugId, Integer quantity, Long prescriptionId) {
		this.pharmacyId = pharmacyId;
		this.drugId = drugId;
		this.quantity = quantity;
		this.prescriptionId = prescriptionId;
	}
}
