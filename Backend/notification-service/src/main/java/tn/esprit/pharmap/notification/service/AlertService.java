package tn.esprit.pharmap.notification.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tn.esprit.pharmap.notification.domain.Alert;
import tn.esprit.pharmap.notification.domain.AlertRepository;
import tn.esprit.pharmap.notification.exception.ApiException;

import java.util.List;

@Service
public class AlertService {
	private final AlertRepository repository;

	public AlertService(AlertRepository repository) {
		this.repository = repository;
	}

	public Alert create(String patientKeycloakId, Long drugId, String city, Double radiusKm) {
		if (patientKeycloakId == null || patientKeycloakId.isBlank()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "patientKeycloakId est obligatoire");
		}
		return repository.save(new Alert(patientKeycloakId, drugId, city, radiusKm));
	}

	public List<Alert> findMine(String patientKeycloakId) {
		if (patientKeycloakId == null || patientKeycloakId.isBlank()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "patientKeycloakId est obligatoire");
		}
		return repository.findByPatientKeycloakIdOrderByCreatedAtDesc(patientKeycloakId);
	}

	public void delete(String id) {
		Alert alert = repository.findById(id)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Alerte introuvable"));
		alert.deactivate();
		repository.save(alert);
	}
}
