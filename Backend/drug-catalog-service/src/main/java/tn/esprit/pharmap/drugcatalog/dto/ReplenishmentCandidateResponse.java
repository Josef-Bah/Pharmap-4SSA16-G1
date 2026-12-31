package tn.esprit.pharmap.drugcatalog.dto;

public record ReplenishmentCandidateResponse(DrugResponse drug, int totalQuantity, int threshold) {
}
