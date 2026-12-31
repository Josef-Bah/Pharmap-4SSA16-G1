package tn.esprit.pharmap.notification.domain;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface NotificationRepository extends MongoRepository<Notification, String> {
	List<Notification> findByRecipientKeycloakIdOrderByCreatedAtDesc(String recipientKeycloakId);
	List<Notification> findByRecipientKeycloakIdAndReadOrderByCreatedAtDesc(
		String recipientKeycloakId, boolean read);
	List<Notification> findByAudienceRoleOrderByCreatedAtDesc(String audienceRole);
}
