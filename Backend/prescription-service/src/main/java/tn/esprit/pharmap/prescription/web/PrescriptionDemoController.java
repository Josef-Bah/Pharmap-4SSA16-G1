package tn.esprit.pharmap.prescription.web;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/prescriptions")
class PrescriptionDemoController {

	@GetMapping("/me")
	@Operation(summary = "List current patient's prescriptions", description = "Gateway smoke-test endpoint. Returns an empty list until authentication and prescription persistence are implemented.")
	List<Map<String, Object>> listCurrentPatientPrescriptions() {
		return List.of();
	}
}
