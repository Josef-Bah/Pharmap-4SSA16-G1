package tn.esprit.pharmap.stock.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(StockProperties.class)
public class StockConfig {

    /** Horloge injectable : permet de tester les expirations sans attendre. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Active les tâches planifiées (relais outbox, expiration). Désactivable en test. */
    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "pharmap.scheduling.enabled", havingValue = "true", matchIfMissing = true)
    static class SchedulingConfig {
    }
}
