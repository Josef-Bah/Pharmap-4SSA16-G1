package tn.esprit.pharmap.prescription.integration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Client synchrone vers pharmacy-service (résolu via Eureka, ou via l'URL de configuration). */
@FeignClient(name = "pharmacy-service", contextId = "pharmacyClient", url = "${pharmap.clients.pharmacy.url:}")
public interface PharmacyClient {

    @GetMapping("/api/pharmacies/{id}")
    RemoteDtos.Pharmacy getPharmacy(@PathVariable("id") long id);
}
