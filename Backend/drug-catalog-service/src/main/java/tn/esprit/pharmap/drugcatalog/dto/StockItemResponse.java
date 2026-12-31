package tn.esprit.pharmap.drugcatalog.dto;

import java.time.Instant;

public record StockItemResponse(Long pharmacyId, Long drugId, int quantity, Instant updatedAt) {
}
