package tn.esprit.pharmap.stock.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmap.stock.dto.StockItemResponse;
import tn.esprit.pharmap.stock.entity.StockItem;
import tn.esprit.pharmap.stock.repository.StockItemRepository;

import java.util.Collection;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StockInventoryService {

    private final StockItemRepository stockItemRepository;

    @Transactional(readOnly = true)
    public List<StockItemResponse> findByDrugId(Long drugId) {
        return stockItemRepository.findByDrugId(drugId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StockItemResponse> findByDrugIds(Collection<Long> drugIds) {
        if (drugIds == null || drugIds.isEmpty()) {
            return List.of();
        }
        return stockItemRepository.findByDrugIdIn(drugIds).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public StockItemResponse setQuantity(Long pharmacyId, Long drugId, int quantity) {
        StockItem item = stockItemRepository.findByPharmacyIdAndDrugId(pharmacyId, drugId)
                .orElseGet(() -> StockItem.builder()
                        .pharmacyId(pharmacyId)
                        .drugId(drugId)
                        .build());
        item.setQuantity(quantity);
        return toResponse(stockItemRepository.save(item));
    }

    private StockItemResponse toResponse(StockItem item) {
        return new StockItemResponse(item.getPharmacyId(), item.getDrugId(), item.getQuantity(), item.getUpdatedAt());
    }
}
