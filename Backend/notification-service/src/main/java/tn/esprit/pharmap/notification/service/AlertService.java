package tn.esprit.pharmap.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.pharmap.notification.client.DrugCatalogClient;
import tn.esprit.pharmap.notification.client.PharmacyServiceClient;
import tn.esprit.pharmap.notification.client.StockServiceClient;
import tn.esprit.pharmap.notification.dto.AlertRequest;
import tn.esprit.pharmap.notification.dto.AlertEvaluationResponse;
import tn.esprit.pharmap.notification.dto.DrugCatalogResponse;
import tn.esprit.pharmap.notification.dto.PharmacyResponse;
import tn.esprit.pharmap.notification.dto.StockItemResponse;
import tn.esprit.pharmap.notification.entity.Alert;
import tn.esprit.pharmap.notification.repository.AlertRepository;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AlertService {

    private final AlertRepository alertRepository;
    private final DrugCatalogClient drugCatalogClient;
    private final StockServiceClient stockServiceClient;
    private final PharmacyServiceClient pharmacyServiceClient;

    public List<Alert> findByPatient(String patientId) {
        return alertRepository.findByPatientId(patientId);
    }

    public Alert create(AlertRequest req, String patientId) {
        DrugCatalogResponse drug = requireAvailableDrug(req.drugId());
        if (availableQuantity(req.drugId(), req.city()) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The drug is already available in the requested city; a restock alert is not needed");
        }
        Alert alert = Alert.builder()
                .patientId(patientId)
                .drugId(req.drugId())
                .city(req.city() == null || req.city().isBlank() ? null : req.city().trim())
                .radiusKm(req.radiusKm())
                .build();
        Alert saved = alertRepository.save(alert);
        log.info("Created restock alert for patient={}, drug={}, catalogDrug={}",
                patientId, req.drugId(), drug.brandName());
        return saved;
    }

    public AlertEvaluationResponse evaluate(String id, String patientId) {
        Alert alert = findOwnedAlert(id, patientId);
        if (!alert.isActive()) {
            return new AlertEvaluationResponse(id, alert.getDrugId(), null, false, 0, "INACTIVE");
        }

        DrugCatalogResponse drug = findDrug(alert.getDrugId());
        if (!"AVAILABLE".equalsIgnoreCase(drug.status())) {
            return new AlertEvaluationResponse(
                    id, drug.id(), drug.brandName(), true, 0, "DRUG_WITHDRAWN");
        }
        int availableQuantity = availableQuantity(alert.getDrugId(), alert.getCity());
        String status = availableQuantity > 0 ? "AVAILABLE_NOW" : "WAITING_FOR_RESTOCK";
        return new AlertEvaluationResponse(
                id,
                drug.id(),
                drug.brandName(),
                true,
                availableQuantity,
                status);
    }

    public void delete(String id, String patientId) {
        Alert alert = findOwnedAlert(id, patientId);
        alertRepository.delete(alert);
        log.info("Deleted alert id: {}", id);
    }

    private Alert findOwnedAlert(String id, String patientId) {
        Alert alert = alertRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alert not found: " + id));
        if (!alert.getPatientId().equals(patientId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Alert not found: " + id);
        }
        return alert;
    }

    private DrugCatalogResponse requireAvailableDrug(Long drugId) {
        DrugCatalogResponse drug = findDrug(drugId);
        if (!"AVAILABLE".equalsIgnoreCase(drug.status())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Restock alerts cannot be created for a withdrawn medicine");
        }
        return drug;
    }

    private DrugCatalogResponse findDrug(Long drugId) {
        try {
            return drugCatalogClient.findById(drugId);
        } catch (FeignException.NotFound exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Drug not found: " + drugId, exception);
        }
    }

    private int availableQuantity(Long drugId, String city) {
        Set<Long> pharmacyIds = pharmacyServiceClient.findActive(city).stream()
                .filter(PharmacyResponse::active)
                .map(PharmacyResponse::id)
                .collect(Collectors.toSet());
        return stockServiceClient.findByDrugId(drugId).stream()
                .filter(item -> item.quantity() > 0)
                .filter(item -> pharmacyIds.contains(item.pharmacyId()))
                .mapToInt(StockItemResponse::quantity)
                .sum();
    }
}
