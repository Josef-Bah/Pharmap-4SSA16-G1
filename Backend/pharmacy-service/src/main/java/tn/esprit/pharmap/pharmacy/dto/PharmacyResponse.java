package tn.esprit.pharmap.pharmacy.dto;

public record PharmacyResponse(Long id, String name, String city, String address, String phone, boolean active) {
}
