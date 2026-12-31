package tn.esprit.pharmap.prescription.integration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/** Client synchrone vers drug-catalog-service (résolu via Eureka, ou via l'URL de configuration). */
@FeignClient(name = "drug-catalog-service", contextId = "drugCatalogClient", url = "${pharmap.clients.drug-catalog.url:}")
public interface DrugCatalogClient {

    @GetMapping("/api/drugs/{id}")
    RemoteDtos.Drug getDrug(@PathVariable("id") long id);

    @GetMapping("/api/drugs/{id}/equivalents")
    List<RemoteDtos.Drug> getEquivalents(@PathVariable("id") long id);
}
