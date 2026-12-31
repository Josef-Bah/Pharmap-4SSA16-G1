package tn.esprit.pharmap.drugcatalog.actuator;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.drugcatalog.entity.DrugStatus;
import tn.esprit.pharmap.drugcatalog.repository.DrugRepository;

/**
 * Custom HealthIndicator as requested in "Atelier Observabilité avec Spring Boot Actuator".
 * It reports custom health details to /actuator/health and to Eureka.
 */
@Component
@RequiredArgsConstructor
public class DrugCatalogHealthIndicator implements HealthIndicator {

    private final DrugRepository drugRepository;

    @Override
    public Health health() {
        try {
            long totalDrugs = drugRepository.count();
            long availableDrugs = drugRepository.findByStatus(DrugStatus.AVAILABLE).size();

            return Health.up()
                    .withDetail("service", "drug-catalog-service")
                    .withDetail("database", "MySQL (pharmap_drugcatalog) connected")
                    .withDetail("totalDrugs", totalDrugs)
                    .withDetail("availableDrugs", availableDrugs)
                    .withDetail("status", "OPERATIONAL")
                    .build();
        } catch (Exception ex) {
            return Health.down()
                    .withDetail("service", "drug-catalog-service")
                    .withDetail("error", "Database connection failure: " + ex.getMessage())
                    .build();
        }
    }
}
