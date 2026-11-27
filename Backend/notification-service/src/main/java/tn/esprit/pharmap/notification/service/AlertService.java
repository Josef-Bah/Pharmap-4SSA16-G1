package tn.esprit.pharmap.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tn.esprit.pharmap.notification.dto.AlertRequest;
import tn.esprit.pharmap.notification.entity.Alert;
import tn.esprit.pharmap.notification.repository.AlertRepository;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
@Slf4j
public class AlertService {

    private final AlertRepository alertRepository;

    public List<Alert> findByPatient(String patientId) {
        return alertRepository.findByPatientId(patientId);
    }

    public Alert create(AlertRequest req) {
        Alert alert = Alert.builder()
                .patientId(req.patientId())
                .drugId(req.drugId())
                .city(req.city())
                .radiusKm(req.radiusKm())
                .build();
        Alert saved = alertRepository.save(alert);
        log.info("Created alert for patient: {}, drug: {}", req.patientId(), req.drugId());
        return saved;
    }

    public void delete(String id) {
        Alert alert = alertRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Alert not found with id: " + id));
        alertRepository.delete(alert);
        log.info("Deleted alert id: {}", id);
    }
}
