package tn.esprit.pharmap.stock.integration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Map;

/** Client synchrone vers drug-catalog-service. */
@FeignClient(name = "drug-catalog-service", contextId = "drugCatalogClient", url = "${pharmap.clients.drug-catalog.url:}")
public interface DrugCatalogClient {

    @GetMapping("/api/drugs/{id}")
    Map<String, Object> getDrug(@PathVariable("id") long id);
}
