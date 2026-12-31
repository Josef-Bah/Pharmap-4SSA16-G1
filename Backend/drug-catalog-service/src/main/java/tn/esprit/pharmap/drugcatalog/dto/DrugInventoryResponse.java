package tn.esprit.pharmap.drugcatalog.dto;

import java.util.List;

public record DrugInventoryResponse(DrugResponse drug, int totalQuantity, List<StockItemResponse> pharmacies) {
}
