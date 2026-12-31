package tn.esprit.pharmap.stock.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.pharmap.stock.entity.StockItem;
import tn.esprit.pharmap.stock.repository.StockItemRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StockInventoryServiceTest {

    @Mock
    private StockItemRepository stockItemRepository;

    @InjectMocks
    private StockInventoryService stockInventoryService;

    @Test
    void setQuantityCreatesAnInventoryRowWhenItDoesNotExist() {
        when(stockItemRepository.findByPharmacyIdAndDrugId(10L, 7L)).thenReturn(Optional.empty());
        when(stockItemRepository.save(any(StockItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = stockInventoryService.setQuantity(10L, 7L, 12);

        assertEquals(10L, result.pharmacyId());
        assertEquals(7L, result.drugId());
        assertEquals(12, result.quantity());
        verify(stockItemRepository).save(any(StockItem.class));
    }
}
