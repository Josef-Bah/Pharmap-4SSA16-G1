package tn.esprit.pharmap.pharmacy.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "pharmacies")
public class Pharmacy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 255)
    private String address;

    @Column(nullable = false, length = 100)
    private String city;

    private Double latitude;

    private Double longitude;

    @Column(length = 30)
    private String phone;

    @Column(length = 80)
    private String licenseNumber;

    @Column(length = 100)
    private String pharmacistKeycloakId;

    protected Pharmacy() {
    }

    public Pharmacy(String name, String address, String city, Double latitude, Double longitude,
                    String phone, String licenseNumber, String pharmacistKeycloakId) {
        this.name = name;
        this.address = address;
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
        this.phone = phone;
        this.licenseNumber = licenseNumber;
        this.pharmacistKeycloakId = pharmacistKeycloakId;
    }

    public void update(String name, String address, String city, Double latitude, Double longitude,
                       String phone, String licenseNumber, String pharmacistKeycloakId) {
        this.name = name;
        this.address = address;
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
        this.phone = phone;
        this.licenseNumber = licenseNumber;
        this.pharmacistKeycloakId = pharmacistKeycloakId;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getCity() {
        return city;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public String getPhone() {
        return phone;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public String getPharmacistKeycloakId() {
        return pharmacistKeycloakId;
    }
}
