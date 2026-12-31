package tn.esprit.pharmap.prescription.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutorService;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Paramètres des circuit breakers protégeant les appels vers drug-catalog, pharmacy et stock :
 * au-delà de 50 % d'échecs sur 10 appels, le circuit s'ouvre 10 s (réponse 503 immédiate) ;
 * un appel de plus de 3 s est considéré comme un échec.
 */
@Configuration
public class ResilienceConfig {

    @Bean
    Customizer<Resilience4JCircuitBreakerFactory> securityContextExecutor(ExecutorService remoteCallsExecutor) {
        return factory -> factory.configureExecutorService(remoteCallsExecutor);
    }

    /**
     * Le circuit breaker exécute l'appel Feign dans un autre thread (pour pouvoir le couper après 3 s), or Spring
     * Security range l'utilisateur dans le thread de la requête. Cet exécuteur recopie l'utilisateur dans le
     * nouveau thread : sans lui, l'intercepteur Feign ne trouverait aucun jeton.
     */
    @Bean(destroyMethod = "shutdown")
    ExecutorService remoteCallsExecutor() {
        return new DelegatingSecurityContextExecutorService(Executors.newCachedThreadPool());
    }

    @Bean
    Customizer<Resilience4JCircuitBreakerFactory> defaultCircuitBreakers() {
        return factory -> factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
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
    }
}
