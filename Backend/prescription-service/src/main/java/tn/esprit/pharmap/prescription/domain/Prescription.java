package tn.esprit.pharmap.prescription.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Ordonnance déposée par un patient et destinée à une pharmacie.
 * Les lignes sont une composition : elles n'existent pas sans leur ordonnance.
 */
@Entity
@Table(name = "prescription", indexes = {
        @Index(name = "idx_prescription_patient", columnList = "patient_keycloak_id"),
        @Index(name = "idx_prescription_pharmacy_status", columnList = "pharmacy_id,status")
})
public class Prescription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "patient_keycloak_id", nullable = false, length = 100)
    private String patientKeycloakId;

    @Column(name = "pharmacy_id", nullable = false)
    private Long pharmacyId;

    @Column(nullable = false, length = 120)
    private String doctorName;

    @Column(nullable = false)
    private LocalDate issueDate;

    @Column(nullable = false)
    private LocalDate expiryDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PrescriptionStatus status = PrescriptionStatus.PENDING;

    @Column(length = 500)
    private String rejectionReason;

    @Column(nullable = false)
    private Instant createdAt;

    /** Date de la décision du pharmacien (validation ou rejet). */
    private Instant decidedAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "prescription", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("id ASC")
    private List<PrescriptionLine> lines = new ArrayList<>();

    protected Prescription() {
        // requis par JPA
    }

    public Prescription(String patientKeycloakId, Long pharmacyId, String doctorName,
                        LocalDate issueDate, LocalDate expiryDate, Instant createdAt) {
        this.patientKeycloakId = patientKeycloakId;
        this.pharmacyId = pharmacyId;
        this.doctorName = doctorName;
        this.issueDate = issueDate;
        this.expiryDate = expiryDate;
        this.createdAt = createdAt;
    }

    /** Ajoute une ligne en synchronisant les deux côtés de la relation. */
    public void addLine(PrescriptionLine line) {
        lines.add(line);
        line.attachTo(this);
    }

    public Optional<PrescriptionLine> lineFor(long drugId) {
        return lines.stream().filter(l -> l.getDrugId() == drugId).findFirst();
    }

    public boolean isExpiredOn(LocalDate day) {
        return expiryDate.isBefore(day);
    }

    /** Vrai quand toutes les quantités prescrites sont couvertes par des réservations. */
    public boolean isFullyReserved() {
        return !lines.isEmpty() && lines.stream().allMatch(PrescriptionLine::isFullyReserved);
    }

    public void markValidated(Instant when) {
        this.status = PrescriptionStatus.VALIDATED;
        this.rejectionReason = null;
        this.decidedAt = when;
    }

    public void markRejected(String reason, Instant when) {
        this.status = PrescriptionStatus.REJECTED;
        this.rejectionReason = reason;
        this.decidedAt = when;
    }

    public void markUsed() {
        this.status = PrescriptionStatus.USED;
    }

    public void markExpired() {
        this.status = PrescriptionStatus.EXPIRED;
    }

    public void reopenAfterRelease() {
        this.status = PrescriptionStatus.VALIDATED;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPatientKeycloakId() {
        return patientKeycloakId;
    }

    public Long getPharmacyId() {
        return pharmacyId;
    }

    public String getDoctorName() {
        return doctorName;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public PrescriptionStatus getStatus() {
        return status;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public List<PrescriptionLine> getLines() {
        return lines;
    }
}
