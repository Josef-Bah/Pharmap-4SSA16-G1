package tn.esprit.pharmap.drugcatalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "drugs")
public class Drug {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String brandName;

    @Column(nullable = false, length = 160)
    private String dci;

    @Column(nullable = false, length = 80)
    private String form;

    @Column(nullable = false, length = 80)
    private String dosage;

    @Column(length = 120)
    private String laboratory;

    @Column(nullable = false)
    private boolean requiresPrescription;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal price;

    @Column(nullable = false, length = 20)
    private String status = "AVAILABLE";

    private Long categoryId;

    protected Drug() {
    }

    public Drug(String brandName, String dci, String form, String dosage, String laboratory,
                boolean requiresPrescription, BigDecimal price, String status, Long categoryId) {
        this.brandName = brandName;
        this.dci = dci;
        this.form = form;
        this.dosage = dosage;
        this.laboratory = laboratory;
        this.requiresPrescription = requiresPrescription;
        this.price = price;
        this.status = status == null ? "AVAILABLE" : status;
        this.categoryId = categoryId;
    }

    public void update(String brandName, String dci, String form, String dosage, String laboratory,
                       boolean requiresPrescription, BigDecimal price, String status, Long categoryId) {
        this.brandName = brandName;
        this.dci = dci;
        this.form = form;
        this.dosage = dosage;
        this.laboratory = laboratory;
        this.requiresPrescription = requiresPrescription;
        this.price = price;
        if (status != null) {
            this.status = status;
        }
        this.categoryId = categoryId;
    }

    public Long getId() {
        return id;
    }

    public String getBrandName() {
        return brandName;
    }

    public String getDci() {
        return dci;
    }

    public String getForm() {
        return form;
    }

    public String getDosage() {
        return dosage;
    }

    public String getLaboratory() {
        return laboratory;
    }

    public boolean isRequiresPrescription() {
        return requiresPrescription;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public String getStatus() {
        return status;
    }

    public Long getCategoryId() {
        return categoryId;
    }
}
