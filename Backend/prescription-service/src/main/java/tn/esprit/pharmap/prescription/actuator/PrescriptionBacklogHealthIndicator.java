package tn.esprit.pharmap.prescription.actuator;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.prescription.service.PrescriptionService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Indicateur métier exposé dans /actuator/health (composant {@code prescriptionBacklog}) :
 * nombre d'ordonnances par statut, et alerte si des ordonnances attendent la décision du pharmacien
 * depuis trop longtemps. Il reste UP (l'alerte est dans les détails) pour ne pas retirer l'instance d'Eureka :
 * un retard de traitement n'empêche pas le service de répondre.
 */
@Component("prescriptionBacklog")
public class PrescriptionBacklogHealthIndicator implements HealthIndicator {

    private final PrescriptionService service;
    private final Clock clock;
    private final Duration maxWait;

    public PrescriptionBacklogHealthIndicator(PrescriptionService service, Clock clock,
                                              @Value("${pharmap.prescription.max-pending-hours:24}") long maxPendingHours) {
        this.service = service;
        this.clock = clock;
        this.maxWait = Duration.ofHours(maxPendingHours);
    }

    @Override
    public Health health() {
        long late = service.pendingOlderThan(Instant.now(clock).minus(maxWait));
        return Health.up()
                .withDetail("alert", late > 0
                        ? late + " ordonnance(s) en attente depuis plus de " + maxWait.toHours() + " h"
                        : "aucune")
                .withDetail("byStatus", service.countsByStatus())
                .withDetail("pendingOlderThanHours", maxWait.toHours())
                .withDetail("latePending", late)
                .build();
    }
}
