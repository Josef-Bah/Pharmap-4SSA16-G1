package tn.esprit.pharmap.notification.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tn.esprit.pharmap.notification.client.DrugClient;
import tn.esprit.pharmap.notification.exception.NotFoundException;
import tn.esprit.pharmap.notification.model.Alert;
import tn.esprit.pharmap.notification.repository.AlertRepository;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AlertService {

    private final AlertRepository alerts;
    private final DrugClient drugs;

    public List<Alert> list(String patientId) {
        return alerts.findByPatientIdOrderByCreatedAtDesc(patientId);
    }

    /** The drug name is only informative: a catalogue that is down does not prevent the subscription. */
    public Alert create(String patientId, Long drugId, String city, String authorization) {
        String normalizedCity = city == null || city.isBlank() ? null : city.strip();
        // insert, not save: the unique index refuses a second identical alert (409)
        return alerts.insert(new Alert(null, patientId, drugId, drugs.get(drugId, authorization).brandName(),
                normalizedCity, Instant.now()));
    }

    public void delete(String patientId, String id) {
        alerts.delete(alerts.findByIdAndPatientId(id, patientId)
                .orElseThrow(() -> new NotFoundException("Alert", id)));
    }
}
