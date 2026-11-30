package tn.esprit.pharmap.reservation.web;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reservations")
class ReservationDemoController {

	@GetMapping("/me")
	@Operation(summary = "List current patient's reservations", description = "Gateway smoke-test endpoint. Returns an empty list until authentication and reservation persistence are implemented.")
	List<Map<String, Object>> listCurrentPatientReservations() {
		return List.of();
	}
}
