package tn.esprit.pharmap.notification.domain;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface AlertRepository extends MongoRepository<Alert, String> {
	List<Alert> findByPatientKeycloakIdOrderByCreatedAtDesc(String patientKeycloakId);
	List<Alert> findByDrugIdAndActive(Long drugId, boolean active);
}
