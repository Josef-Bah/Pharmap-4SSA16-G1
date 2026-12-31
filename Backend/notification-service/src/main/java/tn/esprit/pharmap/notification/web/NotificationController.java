package tn.esprit.pharmap.notification.web;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.pharmap.notification.service.AlertService;
import tn.esprit.pharmap.notification.service.NotificationService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api")
@SecurityRequirement(name = "bearerAuth")
public class NotificationController {
	private final NotificationService notificationService;
	private final AlertService alertService;

	public NotificationController(NotificationService notificationService,
								  AlertService alertService) {
		this.notificationService = notificationService;
		this.alertService = alertService;
	}

	@PostMapping("/alerts")
	@PreAuthorize("hasRole('PATIENT')")
	public ResponseEntity<AlertResponse> createAlert(
		@RequestHeader(value = "X-Patient-Id", required = false) String patientId,
		@AuthenticationPrincipal Jwt jwt,
		@Valid @RequestBody AlertRequest request) {
		var alert = alertService.create(patientId(jwt, patientId), request.drugId(),
			request.city(), request.radiusKm());
		return ResponseEntity.created(URI.create("/api/alerts/" + alert.getId()))
			.body(AlertResponse.from(alert));
	}

	@GetMapping("/alerts/me")
	@PreAuthorize("hasRole('PATIENT')")
	public List<AlertResponse> findMyAlerts(
		@RequestHeader(value = "X-Patient-Id", required = false) String patientId,
		@AuthenticationPrincipal Jwt jwt) {
		return alertService.findMine(patientId(jwt, patientId)).stream()
			.map(AlertResponse::from).toList();
	}

	@DeleteMapping("/alerts/{id}")
	@PreAuthorize("hasRole('PATIENT')")
	public ResponseEntity<Void> deleteAlert(@PathVariable String id) {
		alertService.delete(id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/notifications/me")
	@PreAuthorize("hasAnyRole('PATIENT','PHARMACIST')")
	public List<NotificationResponse> findMine(
		@RequestHeader(value = "X-Patient-Id", required = false) String patientId,
		@AuthenticationPrincipal Jwt jwt,
		@RequestParam(required = false) Boolean unread) {
		return notificationService.findMine(patientId(jwt, patientId), unread).stream()
			.map(NotificationResponse::from).toList();
	}

	@GetMapping("/notifications/role/{role}")
	@PreAuthorize("hasAnyRole('PATIENT','PHARMACIST')")
	public List<NotificationResponse> findByRole(@PathVariable String role) {
		return notificationService.findByRole(role.toUpperCase()).stream()
			.map(NotificationResponse::from).toList();
	}

	@GetMapping("/notifications/{id}")
	@PreAuthorize("hasAnyRole('PATIENT','PHARMACIST')")
	public NotificationResponse findById(@PathVariable String id) {
		return NotificationResponse.from(notificationService.findById(id));
	}

	@PostMapping("/notifications")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<NotificationResponse> create(
		@Valid @RequestBody NotificationRequest request) {
		var notification = notificationService.create(request.recipientKeycloakId(),
			request.audienceRole(), request.type(), request.title(), request.message(),
			request.referenceId(), request.payload());
		return ResponseEntity.created(URI.create("/api/notifications/" + notification.getId()))
			.body(NotificationResponse.from(notification));
	}

	@PatchMapping("/notifications/{id}/read")
	@PreAuthorize("hasAnyRole('PATIENT','PHARMACIST')")
	public NotificationResponse markRead(@PathVariable String id) {
		return NotificationResponse.from(notificationService.markRead(id));
	}

	@DeleteMapping("/notifications/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<Void> delete(@PathVariable String id) {
		notificationService.delete(id);
		return ResponseEntity.noContent().build();
	}

	private String patientId(Jwt jwt, String headerPatientId) {
		return jwt != null ? jwt.getSubject() : headerPatientId;
	}
}
