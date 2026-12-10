package tn.esprit.pharmap.prescription.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Ligne d'ordonnance : un médicament, une quantité, une posologie. */
@Entity
@Table(name = "prescription_line",
        uniqueConstraints = @UniqueConstraint(name = "uk_line_prescription_drug", columnNames = {"prescription_id", "drug_id"}))
public class PrescriptionLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prescription_id", nullable = false)
    private Prescription prescription;

    @Column(name = "drug_id", nullable = false)
    private long drugId;

    /** Nom du médicament relevé dans le catalogue au moment du dépôt (affichage sans appel distant). */
    @Column(length = 200)
    private String drugName;

    @Column(nullable = false)
    private int quantity;

    @Column(length = 300)
    private String posology;

    /** Quantité déjà couverte par des réservations acceptées (mise à jour par les événements). */
    @Column(nullable = false)
    private int reservedQuantity;

    protected PrescriptionLine() {
        // requis par JPA
    }

    public PrescriptionLine(long drugId, String drugName, int quantity, String posology) {
        this.drugId = drugId;
        this.drugName = drugName;
        this.quantity = quantity;
        this.posology = posology;
    }

    void attachTo(Prescription owner) {
        this.prescription = owner;
    }

    public int remaining() {
        return Math.max(0, quantity - reservedQuantity);
    }

    public boolean isFullyReserved() {
        return reservedQuantity >= quantity;
    }

    /** Réserve au plus {@code requested} unités et renvoie la quantité effectivement réservée. */
    public int reserve(int requested) {
        int granted = Math.min(requested, remaining());
        reservedQuantity += granted;
        return granted;
    }

    public void release(int units) {
        reservedQuantity = Math.max(0, reservedQuantity - units);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Prescription getPrescription() {
        return prescription;
    }

    public long getDrugId() {
        return drugId;
    }

    public String getDrugName() {
        return drugName;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getPosology() {
        return posology;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
    }
}
