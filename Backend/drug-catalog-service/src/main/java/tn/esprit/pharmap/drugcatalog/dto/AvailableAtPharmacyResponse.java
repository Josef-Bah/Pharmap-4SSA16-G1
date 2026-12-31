package tn.esprit.pharmap.drugcatalog.dto;

public record AvailableAtPharmacyResponse(DrugResponse drug, PharmacyResponse pharmacy, int quantity) {
}
