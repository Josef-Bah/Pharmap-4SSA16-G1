package tn.esprit.pharmap.notification.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.pharmap.notification.entity.Alert;

import java.util.List;

@Repository
public interface AlertRepository extends MongoRepository<Alert, String> {
    List<Alert> findByPatientId(String patientId);
    List<Alert> findByDrugIdAndActiveTrue(Long drugId);
}
