package tn.esprit.pharmap.drugcatalog.dto;

public record PharmacyResponse(Long id, String name, String city, String address, String phone, boolean active) {
}
