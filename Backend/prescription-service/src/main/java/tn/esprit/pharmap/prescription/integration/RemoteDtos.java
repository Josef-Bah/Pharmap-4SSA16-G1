package tn.esprit.pharmap.prescription.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/**
 * Vues locales des ressources des autres microservices : uniquement les champs utiles ici
 * (les champs inconnus sont ignorés, un service peut donc évoluer sans casser ce client).
 */
public final class RemoteDtos {

    private RemoteDtos() {
    }

    /** drug-catalog-service : GET /api/drugs/{id}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Drug(Long id, String brandName, String dci, String form, String dosage,
                       boolean requiresPrescription, BigDecimal price, String status) {

        public boolean isWithdrawn() {
            return "WITHDRAWN".equalsIgnoreCase(status);
        }

        public String label() {
            return dosage == null || dosage.isBlank() ? brandName : brandName + " " + dosage;
        }
    }

    /** pharmacy-service : GET /api/pharmacies/{id}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Pharmacy(Long id, String name, String address, String city, String phone) {
    }

    /** stock-service : GET /api/stocks... */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record StockItem(Long id, Long pharmacyId, Long drugId, int quantity, int reservedQuantity,
                            int available, String level) {
    }
}
