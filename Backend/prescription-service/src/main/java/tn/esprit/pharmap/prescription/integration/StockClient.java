package tn.esprit.pharmap.prescription.integration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/** Client synchrone vers stock-service (résolu via Eureka, ou via l'URL de configuration). */
@FeignClient(name = "stock-service", contextId = "stockClient", url = "${pharmap.clients.stock.url:}")
public interface StockClient {

    /** Stock complet d'une pharmacie. */
    @GetMapping("/api/stocks/pharmacy/{pharmacyId}")
    List<RemoteDtos.StockItem> stockOfPharmacy(@PathVariable("pharmacyId") long pharmacyId);

    /** Pharmacies disposant d'au moins {@code minQuantity} unités disponibles d'un médicament. */
    @GetMapping("/api/stocks")
    List<RemoteDtos.StockItem> pharmaciesHaving(@RequestParam("drugId") long drugId,
                                                @RequestParam("minQuantity") int minQuantity);
}
