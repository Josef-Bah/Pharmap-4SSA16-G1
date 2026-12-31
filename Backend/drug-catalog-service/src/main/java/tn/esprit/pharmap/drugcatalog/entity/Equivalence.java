package tn.esprit.pharmap.drugcatalog.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;

/**
 * Equivalence entity as specified in Pharmap Validation 1 (Slide 12).
 * Une équivalence relie un médicament de référence à un générique (equivalentDrugId),
 * dans les deux sens de recherche.
 */
@Entity
@Table(name = "equivalences", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"drug_id", "equivalent_drug_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Equivalence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @Column(name = "drug_id", nullable = false)
    private Long drugId;

    @NotNull
    @Column(name = "equivalent_drug_id", nullable = false)
    private Long equivalentDrugId;
}
