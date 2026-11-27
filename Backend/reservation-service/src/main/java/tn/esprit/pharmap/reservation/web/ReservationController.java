package tn.esprit.pharmap.reservation.web;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.pharmap.reservation.domain.ReservationStatus;
import tn.esprit.pharmap.reservation.service.ReservationService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {
	private final ReservationService reservationService;

	public ReservationController(ReservationService reservationService) {
		this.reservationService = reservationService;
	}

	@PostMapping
	public ResponseEntity<ReservationResponse> create(
		@RequestHeader(value = "X-Patient-Id", required = false) String patientId,
		@Valid @RequestBody ReservationRequest request) {
		var reservation = reservationService.create(patientId, request);
		return ResponseEntity.created(URI.create("/api/reservations/" + reservation.getId()))
			.body(ReservationResponse.from(reservation));
	}

	@GetMapping("/me")
	public List<ReservationResponse> findMine(
		@RequestHeader(value = "X-Patient-Id", required = false) String patientId) {
		return reservationService.findMine(patientId).stream()
			.map(ReservationResponse::from)
			.toList();
	}

	@GetMapping("/pharmacy/{pharmacyId}")
	public List<ReservationResponse> findByPharmacy(
		@PathVariable Long pharmacyId,
		@RequestParam(required = false) ReservationStatus status) {
		return reservationService.findByPharmacy(pharmacyId, status).stream()
			.map(ReservationResponse::from)
			.toList();
	}

	@PatchMapping("/{id}/accept")
	public ReservationResponse accept(@PathVariable Long id) {
		return ReservationResponse.from(reservationService.accept(id));
	}

	@PatchMapping("/{id}/pickup")
	public ReservationResponse pickup(@PathVariable Long id) {
		return ReservationResponse.from(reservationService.pickup(id));
	}

	@PatchMapping("/{id}/cancel")
	public ReservationResponse cancel(@PathVariable Long id) {
		return ReservationResponse.from(reservationService.cancel(id));
	}
}
