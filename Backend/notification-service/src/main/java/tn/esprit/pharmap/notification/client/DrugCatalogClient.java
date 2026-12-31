package tn.esprit.pharmap.notification.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.pharmap.notification.dto.DrugCatalogResponse;

@FeignClient(name = "drug-catalog-service")
public interface DrugCatalogClient {

    @GetMapping("/api/drugs/{id}")
    DrugCatalogResponse findById(@PathVariable("id") Long id);
}
