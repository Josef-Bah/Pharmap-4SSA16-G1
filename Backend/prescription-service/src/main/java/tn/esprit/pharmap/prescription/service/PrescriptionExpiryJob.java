package tn.esprit.pharmap.prescription.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Toutes les heures (configurable), passe à EXPIRED les ordonnances échues et publie prescription.expired. */
@Component
public class PrescriptionExpiryJob {

    private final PrescriptionService service;

    public PrescriptionExpiryJob(PrescriptionService service) {
        this.service = service;
    }

    @Scheduled(fixedDelayString = "${pharmap.prescription.expiry-poll-ms:3600000}", initialDelayString = "${pharmap.prescription.expiry-initial-delay-ms:10000}")
    public void expireOverdue() {
        service.expireOverdue();
    }
}
