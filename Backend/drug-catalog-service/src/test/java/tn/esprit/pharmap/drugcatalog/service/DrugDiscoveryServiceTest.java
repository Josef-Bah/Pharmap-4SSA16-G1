package tn.esprit.pharmap.drugcatalog.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.pharmap.drugcatalog.client.PharmacyServiceClient;
import tn.esprit.pharmap.drugcatalog.client.StockServiceClient;
import tn.esprit.pharmap.drugcatalog.dto.AvailableAtPharmacyResponse;
import tn.esprit.pharmap.drugcatalog.dto.DrugResponse;
import tn.esprit.pharmap.drugcatalog.dto.PharmacyResponse;
import tn.esprit.pharmap.drugcatalog.dto.StockItemResponse;
import tn.esprit.pharmap.drugcatalog.entity.DrugStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DrugDiscoveryServiceTest {

    @Mock
    private DrugService drugService;

    @Mock
    private StockServiceClient stockServiceClient;

    @Mock
    private PharmacyServiceClient pharmacyServiceClient;

    @InjectMocks
    private DrugDiscoveryService drugDiscoveryService;

    @Test
    void availablePharmaciesOnlyIncludesPositiveStockAtActivePharmacies() {
        DrugResponse drug = drug(7L, "Doliprane", "4.50");
        when(drugService.findById(7L)).thenReturn(drug);
        when(pharmacyServiceClient.findActive("Tunis")).thenReturn(List.of(
                pharmacy(10L, "Active", true),
                pharmacy(11L, "Inactive", false)));
        when(stockServiceClient.findByDrugIds(List.of(7L))).thenReturn(List.of(
                stock(10L, 7L, 4),
                stock(10L, 7L, 0),
                stock(11L, 7L, 8)));

        List<AvailableAtPharmacyResponse> result =
                drugDiscoveryService.findAvailablePharmacies(7L, "Tunis");

        assertEquals(1, result.size());
        assertEquals("Active", result.get(0).pharmacy().name());
        assertEquals(4, result.get(0).quantity());
    }

    @Test
    void replenishmentCandidatesAggregateQuantitiesAcrossPharmacies() {
        DrugResponse lowStock = drug(7L, "Doliprane", "4.50");
        DrugResponse stocked = drug(8L, "Generic", "3.00");
        when(drugService.search(null, null)).thenReturn(List.of(lowStock, stocked));
        when(stockServiceClient.findByDrugIds(List.of(7L, 8L))).thenReturn(List.of(
                stock(10L, 7L, 2),
                stock(11L, 7L, 1),
                stock(10L, 8L, 6)));

        var result = drugDiscoveryService.findReplenishmentCandidates(3, null);

        assertEquals(1, result.size());
        assertEquals(7L, result.get(0).drug().id());
        assertEquals(3, result.get(0).totalQuantity());
    }

    private DrugResponse drug(Long id, String name, String price) {
        return new DrugResponse(
                id, name, "Paracetamol", "Tablet", "500mg", "Lab", false,
                new BigDecimal(price), DrugStatus.AVAILABLE, null, null);
    }

    private PharmacyResponse pharmacy(Long id, String name, boolean active) {
        return new PharmacyResponse(id, name, "Tunis", "Address", null, active);
    }

    private StockItemResponse stock(Long pharmacyId, Long drugId, int quantity) {
        return new StockItemResponse(pharmacyId, drugId, quantity, Instant.now());
    }
}
