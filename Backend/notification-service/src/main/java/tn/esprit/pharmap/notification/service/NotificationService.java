package tn.esprit.pharmap.notification.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tn.esprit.pharmap.notification.domain.Notification;
import tn.esprit.pharmap.notification.domain.NotificationRepository;
import tn.esprit.pharmap.notification.exception.ApiException;

import java.util.List;
import java.util.Map;

@Service
public class NotificationService {
	private final NotificationRepository repository;

	public NotificationService(NotificationRepository repository) {
		this.repository = repository;
	}

	public Notification create(String recipient, String audienceRole, String type,
							   String title, String message, String referenceId,
							   Map<String, Object> payload) {
		return repository.save(new Notification(
			recipient, audienceRole, type, title, message, referenceId, payload));
	}

	public List<Notification> findMine(String patientKeycloakId, Boolean unread) {
		requirePatient(patientKeycloakId);
		if (unread == null) {
			return repository.findByRecipientKeycloakIdOrderByCreatedAtDesc(patientKeycloakId);
		}
		return repository.findByRecipientKeycloakIdAndReadOrderByCreatedAtDesc(
			patientKeycloakId, !unread);
	}

	public List<Notification> findByRole(String role) {
		return repository.findByAudienceRoleOrderByCreatedAtDesc(role);
	}

	public Notification findById(String id) {
		return repository.findById(id)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notification introuvable"));
	}

	public Notification markRead(String id) {
		Notification notification = findById(id);
		notification.markRead();
		return repository.save(notification);
	}

	public void delete(String id) {
		repository.delete(findById(id));
	}

	private void requirePatient(String patientKeycloakId) {
		if (patientKeycloakId == null || patientKeycloakId.isBlank()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "patientKeycloakId est obligatoire");
		}
	}
}
