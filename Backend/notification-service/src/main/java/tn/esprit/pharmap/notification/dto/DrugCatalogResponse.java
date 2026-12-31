package tn.esprit.pharmap.notification.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DrugCatalogResponse(Long id, String brandName, String dci, String status) {
}
