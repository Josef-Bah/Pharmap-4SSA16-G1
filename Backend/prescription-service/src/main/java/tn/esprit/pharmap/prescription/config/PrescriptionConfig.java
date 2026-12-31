package tn.esprit.pharmap.prescription.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class PrescriptionConfig {

    /** Horloge injectable (fuseau de Tunis) : permet de tester l'expiration sans attendre. */
    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("Africa/Tunis"));
    }

    /** Active les tâches planifiées (expiration des ordonnances). Désactivable en test. */
    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "pharmap.scheduling.enabled", havingValue = "true", matchIfMissing = true)
    static class SchedulingConfig {
    }
}
