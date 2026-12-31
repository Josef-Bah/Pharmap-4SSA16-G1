package tn.esprit.pharmap.notification.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** Synchronous call to drug-catalog-service, which wants a token even for reading. */
@FeignClient(name = "drug-catalog-service", fallback = DrugClient.Unavailable.class)
public interface DrugClient {

    @GetMapping("/api/drugs/{id}")
    Drug get(@PathVariable Long id, @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization);

    record Drug(String brandName) {
    }

    @Component
    class Unavailable implements DrugClient {
        @Override
        public Drug get(Long id, String authorization) {
            return new Drug(null);
        }
    }
}
