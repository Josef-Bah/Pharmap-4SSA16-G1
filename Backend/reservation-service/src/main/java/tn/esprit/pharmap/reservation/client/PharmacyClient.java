package tn.esprit.pharmap.reservation.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "pharmacy-service")
public interface PharmacyClient {
	@GetMapping("/api/pharmacies/{id}")
	Object getPharmacy(@PathVariable("id") Long id);
}
