package tn.esprit.pharmap.notification.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.pharmap.notification.client.DrugCatalogClient;
import tn.esprit.pharmap.notification.client.PharmacyServiceClient;
import tn.esprit.pharmap.notification.client.StockServiceClient;
import tn.esprit.pharmap.notification.dto.AlertEvaluationResponse;
import tn.esprit.pharmap.notification.dto.AlertRequest;
import tn.esprit.pharmap.notification.dto.DrugCatalogResponse;
import tn.esprit.pharmap.notification.dto.PharmacyResponse;
import tn.esprit.pharmap.notification.dto.StockItemResponse;
import tn.esprit.pharmap.notification.entity.Alert;
import tn.esprit.pharmap.notification.repository.AlertRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertServiceTest {

    @Mock
    private AlertRepository alertRepository;

    @Mock
    private DrugCatalogClient drugCatalogClient;

    @Mock
    private StockServiceClient stockServiceClient;

    @Mock
    private PharmacyServiceClient pharmacyServiceClient;

    @InjectMocks
    private AlertService alertService;

    @Test
    void createRejectsAnAlertWhenMedicineIsAlreadyInStockInTheCity() {
        when(drugCatalogClient.findById(7L)).thenReturn(availableDrug());
        when(pharmacyServiceClient.findActive("Tunis")).thenReturn(List.of(
                new PharmacyResponse(10L, "Pharmacy", "Tunis", "Address", null, true)));
        when(stockServiceClient.findByDrugId(7L)).thenReturn(List.of(
                new StockItemResponse(10L, 7L, 2, Instant.now())));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> alertService.create(new AlertRequest(7L, "Tunis", 10), "patient-1"));

        assertEquals(409, exception.getStatusCode().value());
        verify(alertRepository, never()).save(any(Alert.class));
    }

    @Test
    void evaluateReportsLiveAvailabilityFromStockAndPharmacyServices() {
        Alert alert = Alert.builder()
                .id("alert-1")
                .patientId("patient-1")
                .drugId(7L)
                .city("Tunis")
                .active(true)
                .build();
        when(alertRepository.findById("alert-1")).thenReturn(Optional.of(alert));
        when(drugCatalogClient.findById(7L)).thenReturn(availableDrug());
        when(pharmacyServiceClient.findActive("Tunis")).thenReturn(List.of(
                new PharmacyResponse(10L, "Pharmacy", "Tunis", "Address", null, true)));
        when(stockServiceClient.findByDrugId(7L)).thenReturn(List.of(
                new StockItemResponse(10L, 7L, 3, Instant.now())));

        AlertEvaluationResponse result = alertService.evaluate("alert-1", "patient-1");

        assertEquals("AVAILABLE_NOW", result.status());
        assertEquals(3, result.availableQuantity());
        assertEquals("Doliprane", result.drugName());
    }

    @Test
    void patientCannotEvaluateAnotherPatientsAlert() {
        Alert alert = Alert.builder()
                .id("alert-1")
                .patientId("patient-1")
                .drugId(7L)
                .active(true)
                .build();
        when(alertRepository.findById("alert-1")).thenReturn(Optional.of(alert));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> alertService.evaluate("alert-1", "patient-2"));

        assertEquals(404, exception.getStatusCode().value());
        verify(drugCatalogClient, never()).findById(any());
    }

    private DrugCatalogResponse availableDrug() {
        return new DrugCatalogResponse(7L, "Doliprane", "Paracetamol", "AVAILABLE");
    }
}
