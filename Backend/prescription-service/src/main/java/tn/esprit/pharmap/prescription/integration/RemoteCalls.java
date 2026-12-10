package tn.esprit.pharmap.prescription.integration;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.DependencyUnavailable;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Exécute un appel OpenFeign derrière un circuit breaker Resilience4j (un breaker par service appelé).
 * <ul>
 *     <li>404 du service appelé : ce n'est pas une panne, on renvoie {@link Optional#empty()} sans ouvrir le circuit ;</li>
 *     <li>panne, délai dépassé ou circuit ouvert : {@link DependencyUnavailable} (HTTP 503 pour le client).</li>
 * </ul>
 */
@Component
public class RemoteCalls {

    private static final Logger log = LoggerFactory.getLogger(RemoteCalls.class);

    private final CircuitBreakerFactory<?, ?> breakers;

    public RemoteCalls(CircuitBreakerFactory<?, ?> breakers) {
        this.breakers = breakers;
    }

    public <T> Optional<T> find(String service, Supplier<T> call) {
        return breakers.create(service).run(
                () -> {
                    try {
                        return Optional.ofNullable(call.get());
                    } catch (FeignException.NotFound notFound) {
                        return Optional.<T>empty();
                    }
                },
                failure -> {
                    log.warn("Appel à {} impossible : {}", service, failure.toString());
                    throw new DependencyUnavailable(service, failure);
                });
    }

    public <T> T get(String service, Supplier<T> call) {
        return breakers.create(service).run(call, failure -> {
            log.warn("Appel à {} impossible : {}", service, failure.toString());
            throw new DependencyUnavailable(service, failure);
        });
    }
}
