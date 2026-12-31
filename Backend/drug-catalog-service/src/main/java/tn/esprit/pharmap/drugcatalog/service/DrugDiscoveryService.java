package tn.esprit.pharmap.drugcatalog.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmap.drugcatalog.client.PharmacyServiceClient;
import tn.esprit.pharmap.drugcatalog.client.StockServiceClient;
import tn.esprit.pharmap.drugcatalog.dto.*;
import tn.esprit.pharmap.drugcatalog.entity.DrugStatus;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DrugDiscoveryService {

    private final DrugService drugService;
    private final StockServiceClient stockServiceClient;
    private final PharmacyServiceClient pharmacyServiceClient;

    @Transactional(readOnly = true)
    public DrugInventoryResponse getInventory(Long drugId) {
        DrugResponse drug = requireAvailableDrug(drugId);
        List<StockItemResponse> inventory = stockServiceClient.findByDrugId(drugId);
        int total = inventory.stream().mapToInt(StockItemResponse::quantity).sum();
        return new DrugInventoryResponse(drug, total, inventory);
    }

    @Transactional(readOnly = true)
    public List<ReplenishmentCandidateResponse> findReplenishmentCandidates(int threshold, Long categoryId) {
        List<DrugResponse> drugs = drugService.search(null, categoryId).stream()
                .filter(drug -> drug.status() == DrugStatus.AVAILABLE)
                .toList();
        if (drugs.isEmpty()) {
            return List.of();
        }

        List<Long> drugIds = drugs.stream().map(DrugResponse::id).toList();
        Map<Long, Integer> totals = stockServiceClient.findByDrugIds(drugIds).stream()
                .collect(Collectors.groupingBy(
                        StockItemResponse::drugId,
                        Collectors.summingInt(StockItemResponse::quantity)));

        return drugs.stream()
                .map(drug -> new ReplenishmentCandidateResponse(drug, totals.getOrDefault(drug.id(), 0), threshold))
                .filter(candidate -> candidate.totalQuantity() <= threshold)
                .sorted(Comparator.comparingInt(ReplenishmentCandidateResponse::totalQuantity)
                        .thenComparing(candidate -> candidate.drug().brandName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AvailableAtPharmacyResponse> findAvailablePharmacies(Long drugId, String city) {
        DrugResponse drug = requireAvailableDrug(drugId);
        return matchInventoryWithPharmacies(List.of(drug), city);
    }

    @Transactional(readOnly = true)
    public List<AvailableAtPharmacyResponse> findAvailableEquivalents(Long drugId, String city) {
        requireAvailableDrug(drugId);
        List<DrugResponse> alternatives = drugService.findEquivalents(drugId).stream()
                .filter(drug -> drug.status() == DrugStatus.AVAILABLE)
                .toList();
        if (alternatives.isEmpty()) {
            return List.of();
        }
        return matchInventoryWithPharmacies(alternatives, city).stream()
                .sorted(Comparator.comparing((AvailableAtPharmacyResponse result) -> result.drug().price())
                        .thenComparing(result -> result.pharmacy().city())
                        .thenComparing(result -> result.pharmacy().name()))
                .toList();
    }

    private List<AvailableAtPharmacyResponse> matchInventoryWithPharmacies(
            List<DrugResponse> drugs, String city) {
        List<Long> drugIds = drugs.stream().map(DrugResponse::id).toList();
        Map<Long, DrugResponse> drugById = drugs.stream()
                .collect(Collectors.toMap(DrugResponse::id, Function.identity()));
        Map<Long, PharmacyResponse> pharmaciesById = pharmacyServiceClient.findActive(city).stream()
                .filter(PharmacyResponse::active)
                .collect(Collectors.toMap(PharmacyResponse::id, Function.identity()));

        return stockServiceClient.findByDrugIds(drugIds).stream()
                .filter(stock -> stock.quantity() > 0)
                .filter(stock -> drugById.containsKey(stock.drugId()))
                .filter(stock -> pharmaciesById.containsKey(stock.pharmacyId()))
                .map(stock -> new AvailableAtPharmacyResponse(
                        drugById.get(stock.drugId()),
                        pharmaciesById.get(stock.pharmacyId()),
                        stock.quantity()))
                .sorted(Comparator.comparing((AvailableAtPharmacyResponse result) -> result.drug().brandName())
                        .thenComparing(result -> result.pharmacy().name()))
                .toList();
    }

    private DrugResponse requireAvailableDrug(Long drugId) {
        DrugResponse drug = drugService.findById(drugId);
        if (drug.status() != DrugStatus.AVAILABLE) {
            throw new IllegalStateException("Drug " + drugId + " is withdrawn and cannot be dispensed");
        }
        return drug;
    }
}
