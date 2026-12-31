package tn.esprit.pharmap.stock.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutorService;

import java.time.Duration;
import java.util.concurrent.Executors;

/** Paramètres des circuit breakers protégeant les appels vers Pharmacy et Drug-Catalog. */
@Configuration
public class ResilienceConfig {

    @Bean
    Customizer<Resilience4JCircuitBreakerFactory> defaultCircuitBreakers() {
        return factory -> {
            // Le circuit breaker exécute l'appel dans un autre thread : sans ce relais, le contexte de
            // sécurité y serait vide et OpenFeign ne pourrait pas transmettre le jeton.
            factory.configureExecutorService(new DelegatingSecurityContextExecutorService(Executors.newCachedThreadPool()));
            factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
                    .circuitBreakerConfig(CircuitBreakerConfig.custom()
                            .slidingWindowSize(10)
                            .minimumNumberOfCalls(5)
                            .failureRateThreshold(50)
                            .waitDurationInOpenState(Duration.ofSeconds(10))
                            .build())
                    .timeLimiterConfig(TimeLimiterConfig.custom()
                            .timeoutDuration(Duration.ofSeconds(3))
                            .build())
                    .build());
        };
    }
}
