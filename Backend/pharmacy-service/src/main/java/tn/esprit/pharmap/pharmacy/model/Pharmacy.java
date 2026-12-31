package tn.esprit.pharmap.pharmacy.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Aggregate root of the pharmacy bounded context. Opening hours and duty periods
 * only make sense through their pharmacy, so they are persisted and removed with it.
 */
@Entity
@Table(
        name = "pharmacy",
        indexes = @Index(name = "idx_pharmacy_city", columnList = "city"),
        uniqueConstraints = @UniqueConstraint(name = "uk_pharmacy_license", columnNames = "license_number"))
@Getter
@Setter
@NoArgsConstructor
public class Pharmacy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false)
    private String address;

    @Column(nullable = false, length = 80)
    private String city;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Column(length = 20)
    private String phone;

    @Column(name = "license_number", nullable = false, length = 50)
    private String licenseNumber;

    /** Keycloak subject (UUID) of the pharmacist who manages this pharmacy; assigned by an admin. */
    @Column(name = "pharmacist_keycloak_id", length = 64)
    private String pharmacistKeycloakId;

    @OneToMany(mappedBy = "pharmacy", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OpeningHours> openingHours = new ArrayList<>();

    @OneToMany(mappedBy = "pharmacy", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("startDate ASC")
    private List<DutySchedule> dutySchedules = new ArrayList<>();

    public void addOpeningHours(OpeningHours hours) {
        hours.setPharmacy(this);
        openingHours.add(hours);
    }

    public void addDutySchedule(DutySchedule duty) {
        duty.setPharmacy(this);
        dutySchedules.add(duty);
    }

    public void removeDutySchedule(DutySchedule duty) {
        dutySchedules.remove(duty);
        duty.setPharmacy(null);
    }
}
