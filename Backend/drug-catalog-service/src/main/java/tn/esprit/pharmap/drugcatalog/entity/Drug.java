package tn.esprit.pharmap.drugcatalog.entity;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

/**
 * Drug entity as specified in Pharmap Validation 1 (Slide 12).
 * Attributes:
 * - id: Long
 * - brandName: String
 * - dci: String
 * - form: String
 * - dosage: String
 * - laboratory: String
 * - requiresPrescription: boolean
 * - price: BigDecimal
 * - status: DrugStatus (AVAILABLE | WITHDRAWN)
 */
@Entity
@Table(name = "drugs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Drug {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(name = "brand_name", nullable = false, length = 200)
    private String brandName;

    @NotBlank
    @Column(name = "dci", nullable = false, length = 200)
    private String dci;

    @NotBlank
    @Column(name = "form", nullable = false, length = 100)
    private String form;

    @NotBlank
    @Column(name = "dosage", nullable = false, length = 100)
    private String dosage;

    @NotBlank
    @Column(name = "laboratory", nullable = false, length = 150)
    private String laboratory;

    @Column(name = "requires_prescription", nullable = false)
    private boolean requiresPrescription;

    @NotNull
    @DecimalMin("0.0")
    @Column(name = "price", precision = 10, scale = 3, nullable = false)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private DrugStatus status = DrugStatus.AVAILABLE;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "category_id")
    @JsonBackReference
    private Category category;

    /**
     * Checks if this drug has the same active substance (DCI), form and dosage as another drug.
     */
    public boolean isGenericOf(Drug other) {
        if (other == null) return false;
        return this.dci != null && this.dci.equalsIgnoreCase(other.getDci())
                && this.form != null && this.form.equalsIgnoreCase(other.getForm())
                && this.dosage != null && this.dosage.equalsIgnoreCase(other.getDosage());
    }

    /**
     * Marks the drug as withdrawn from the market.
     */
    public void withdraw() {
        this.status = DrugStatus.WITHDRAWN;
    }
}
