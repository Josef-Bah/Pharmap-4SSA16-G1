package tn.esprit.pharmap.notification.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Synchronous call to pharmacy-service, found by name in Eureka. */
@FeignClient(name = "pharmacy-service", fallback = PharmacyClient.Unavailable.class)
public interface PharmacyClient {

    @GetMapping("/api/pharmacies/{id}")
    Pharmacy get(@PathVariable Long id);

    record Pharmacy(String name, String city) {
    }

    /** Service down, too slow or pharmacy unknown: the notification is still sent, with less detail. */
    @Component
    class Unavailable implements PharmacyClient {
        @Override
        public Pharmacy get(Long id) {
            return new Pharmacy("la pharmacie n°" + id, null);
        }
    }
}
