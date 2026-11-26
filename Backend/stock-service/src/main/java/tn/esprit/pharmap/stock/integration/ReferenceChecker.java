package tn.esprit.pharmap.stock.integration;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.stock.service.StockErrors;

import java.util.function.Supplier;

/**
 * Vérifie, avant d'écrire du stock, que la pharmacie et le médicament existent réellement
 * dans leurs services propriétaires (appels synchrones OpenFeign).
 * <p>
 * Chaque appel passe par un circuit breaker : si le service appelé est en panne, on répond
 * 503 plutôt que d'enregistrer un stock non vérifié. Un 404 du service appelé n'est PAS une
 * panne : il est traduit en « référence introuvable » sans ouvrir le circuit.
 */
@Component
public class ReferenceChecker {

    private static final Logger log = LoggerFactory.getLogger(ReferenceChecker.class);

    private final PharmacyClient pharmacies;
    private final DrugCatalogClient drugs;
    private final CircuitBreakerFactory<?, ?> breakers;
    private final boolean enabled;

    public ReferenceChecker(PharmacyClient pharmacies,
                            DrugCatalogClient drugs,
                            CircuitBreakerFactory<?, ?> breakers,
                            @Value("${pharmap.integration.validate-references:false}") boolean enabled) {
        this.pharmacies = pharmacies;
        this.drugs = drugs;
        this.breakers = breakers;
        this.enabled = enabled;
        log.info("Validation des références via OpenFeign : {}", enabled ? "ACTIVÉE" : "désactivée");
    }

    public void assertPharmacyExists(long pharmacyId) {
        if (enabled && !exists("pharmacy-service", () -> pharmacies.getPharmacy(pharmacyId))) {
            throw new StockErrors.ReferenceNotFound("Pharmacie", pharmacyId);
        }
    }

    public void assertDrugExists(long drugId) {
        if (enabled && !exists("drug-catalog-service", () -> drugs.getDrug(drugId))) {
            throw new StockErrors.ReferenceNotFound("Médicament", drugId);
        }
    }

    private boolean exists(String service, Supplier<?> call) {
        return breakers.create(service).run(
                () -> {
                    try {
                        call.get();
                        return true;
                    } catch (FeignException.NotFound notFound) {
                        return false;
                    }
                },
                failure -> {
                    log.warn("Appel à {} impossible : {}", service, failure.toString());
                    throw new StockErrors.DependencyUnavailable(service, failure);
                });
    }
}
