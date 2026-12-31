package tn.esprit.pharmap.prescription.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.ReferenceNotFound;

/**
 * Vérifie auprès de leurs services propriétaires que la pharmacie et les médicaments d'une ordonnance existent
 * (appels synchrones OpenFeign protégés par circuit breaker).
 * <p>
 * Désactivable ({@code pharmap.integration.validate-references=false}) pour développer le service seul :
 * les références sont alors acceptées telles quelles.
 */
@Component
public class ReferenceChecker {

    private static final Logger log = LoggerFactory.getLogger(ReferenceChecker.class);

    static final String PHARMACY_SERVICE = "pharmacy-service";
    static final String DRUG_CATALOG_SERVICE = "drug-catalog-service";

    private final PharmacyClient pharmacies;
    private final DrugCatalogClient drugs;
    private final RemoteCalls remote;
    private final boolean enabled;

    public ReferenceChecker(PharmacyClient pharmacies, DrugCatalogClient drugs, RemoteCalls remote,
                            @Value("${pharmap.integration.validate-references:true}") boolean enabled) {
        this.pharmacies = pharmacies;
        this.drugs = drugs;
        this.remote = remote;
        this.enabled = enabled;
        log.info("Vérification des références via OpenFeign : {}", enabled ? "ACTIVÉE" : "désactivée");
    }

    public void requirePharmacy(long pharmacyId) {
        if (enabled && remote.find(PHARMACY_SERVICE, () -> pharmacies.getPharmacy(pharmacyId)).isEmpty()) {
            throw new ReferenceNotFound("Pharmacie", pharmacyId);
        }
    }

    public RemoteDtos.Drug requireDrug(long drugId) {
        if (!enabled) {
            return new RemoteDtos.Drug(drugId, "Médicament #" + drugId, null, null, null, true, null, "AVAILABLE");
        }
        return remote.find(DRUG_CATALOG_SERVICE, () -> drugs.getDrug(drugId))
                .orElseThrow(() -> new ReferenceNotFound("Médicament", drugId));
    }
}
