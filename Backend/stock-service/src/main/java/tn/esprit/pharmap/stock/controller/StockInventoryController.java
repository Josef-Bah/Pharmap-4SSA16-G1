package tn.esprit.pharmap.stock.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmap.stock.dto.StockItemResponse;
import tn.esprit.pharmap.stock.dto.StockQuantityRequest;
import tn.esprit.pharmap.stock.service.StockInventoryService;

import java.util.List;

@RestController
@RequestMapping("/api/stocks")
@RequiredArgsConstructor
@Validated
@Tag(name = "Stock Inventory", description = "Per-pharmacy medicine inventory")
public class StockInventoryController {

    private final StockInventoryService stockInventoryService;

    @GetMapping("/drugs/{drugId}")
    @Operation(summary = "List quantities of a drug in every pharmacy")
    public ResponseEntity<List<StockItemResponse>> findByDrugId(@PathVariable Long drugId) {
        return ResponseEntity.ok(stockInventoryService.findByDrugId(drugId));
    }

    @GetMapping("/drugs")
    @Operation(summary = "Read inventory for a batch of drug identifiers")
    public ResponseEntity<List<StockItemResponse>> findByDrugIds(
            @RequestParam @NotEmpty List<Long> drugIds) {
        return ResponseEntity.ok(stockInventoryService.findByDrugIds(drugIds));
    }

    @PutMapping("/pharmacies/{pharmacyId}/drugs/{drugId}")
    @Operation(summary = "Set a pharmacy's on-hand quantity for a drug")
    public ResponseEntity<StockItemResponse> setQuantity(
            @PathVariable Long pharmacyId,
            @PathVariable Long drugId,
            @Valid @RequestBody StockQuantityRequest request) {
        return ResponseEntity.ok(stockInventoryService.setQuantity(pharmacyId, drugId, request.quantity()));
    }
}
