package tn.esprit.pharmap.reservation.web;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import tn.esprit.pharmap.reservation.domain.ReservationStatus;
import tn.esprit.pharmap.reservation.service.ReservationService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/reservations")
@SecurityRequirement(name = "bearerAuth")
public class ReservationController {
	private final ReservationService reservationService;

	public ReservationController(ReservationService reservationService) {
		this.reservationService = reservationService;
	}

	@PostMapping
	@PreAuthorize("hasRole('PATIENT')")
	public ResponseEntity<ReservationResponse> create(
		@RequestHeader(value = "X-Patient-Id", required = false) String patientId,
		@AuthenticationPrincipal Jwt jwt,
		@Valid @RequestBody ReservationRequest request) {
		var reservation = reservationService.create(patientId(jwt, patientId), request);
		return ResponseEntity.created(URI.create("/api/reservations/" + reservation.getId()))
			.body(ReservationResponse.from(reservation));
	}

	@GetMapping("/me")
	@PreAuthorize("hasRole('PATIENT')")
	public List<ReservationResponse> findMine(
		@RequestHeader(value = "X-Patient-Id", required = false) String patientId,
		@AuthenticationPrincipal Jwt jwt) {
		return reservationService.findMine(patientId(jwt, patientId)).stream()
			.map(ReservationResponse::from)
			.toList();
	}

	@GetMapping("/{id}")
	@PreAuthorize("hasAnyRole('PATIENT','PHARMACIST')")
	public ReservationResponse findById(@PathVariable Long id) {
		return ReservationResponse.from(reservationService.findById(id));
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('PATIENT')")
	public ReservationResponse update(@PathVariable Long id,
									  @Valid @RequestBody ReservationRequest request) {
		return ReservationResponse.from(reservationService.update(id, request));
	}

	@DeleteMapping("/{id}")
	@PreAuthorize("hasRole('PHARMACIST')")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		reservationService.delete(id);
		return ResponseEntity.noContent().build();
	}

	private String patientId(Jwt jwt, String headerPatientId) {
		return jwt != null ? jwt.getSubject() : headerPatientId;
	}

	@GetMapping("/pharmacy/{pharmacyId}")
	@PreAuthorize("hasRole('PHARMACIST')")
	public List<ReservationResponse> findByPharmacy(
		@PathVariable Long pharmacyId,
		@RequestParam(required = false) ReservationStatus status) {
		return reservationService.findByPharmacy(pharmacyId, status).stream()
			.map(ReservationResponse::from)
			.toList();
	}

	@PatchMapping("/{id}/accept")
	@PreAuthorize("hasRole('PHARMACIST')")
	public ReservationResponse accept(@PathVariable Long id) {
		return ReservationResponse.from(reservationService.accept(id));
	}

	@PatchMapping("/{id}/pickup")
	@PreAuthorize("hasRole('PHARMACIST')")
	public ReservationResponse pickup(@PathVariable Long id) {
		return ReservationResponse.from(reservationService.pickup(id));
	}

	@PatchMapping("/{id}/cancel")
	@PreAuthorize("hasAnyRole('PATIENT','PHARMACIST')")
	public ReservationResponse cancel(@PathVariable Long id) {
		return ReservationResponse.from(reservationService.cancel(id));
	}
}
