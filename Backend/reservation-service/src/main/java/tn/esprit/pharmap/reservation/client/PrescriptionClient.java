package tn.esprit.pharmap.reservation.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "prescription-service")
public interface PrescriptionClient {
	@GetMapping("/api/prescriptions/{id}/covers")
	Boolean covers(@PathVariable("id") Long id, @RequestParam("drugId") Long drugId);
}
