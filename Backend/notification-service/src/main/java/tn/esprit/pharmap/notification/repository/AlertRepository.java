package tn.esprit.pharmap.notification.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.pharmap.notification.model.Alert;

import java.util.List;
import java.util.Optional;

public interface AlertRepository extends MongoRepository<Alert, String> {

    List<Alert> findByPatientIdOrderByCreatedAtDesc(String patientId);

    List<Alert> findByDrugId(Long drugId);

    List<Alert> findByCityIgnoreCase(String city);

    Optional<Alert> findByIdAndPatientId(String id, String patientId);
}
