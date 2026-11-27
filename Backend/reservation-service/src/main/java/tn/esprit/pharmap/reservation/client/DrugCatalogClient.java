package tn.esprit.pharmap.reservation.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "drug-catalog-service")
public interface DrugCatalogClient {
	@GetMapping("/api/drugs/{id}")
	DrugResponse getDrug(@PathVariable("id") Long id);
}
