package tn.esprit.pharmap.pharmacy.web;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pharmacies")
class PharmacyDemoController {

	@GetMapping
	@Operation(summary = "List pharmacies", description = "Gateway smoke-test endpoint. Returns an empty list until pharmacy persistence is implemented.")
	List<Map<String, Object>> listPharmacies(@RequestParam(required = false) String city) {
		return List.of();
	}
}
