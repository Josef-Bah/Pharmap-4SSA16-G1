package tn.esprit.pharmap.notification.dto;

public record PharmacyResponse(Long id, String name, String city, String address, String phone, boolean active) {
}
