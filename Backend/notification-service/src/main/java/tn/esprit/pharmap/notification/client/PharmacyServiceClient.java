package tn.esprit.pharmap.notification.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import tn.esprit.pharmap.notification.dto.PharmacyResponse;

import java.util.List;

@FeignClient(name = "pharmacy-service")
public interface PharmacyServiceClient {

    @GetMapping("/api/pharmacies")
    List<PharmacyResponse> findActive(@RequestParam(value = "city", required = false) String city);

    @GetMapping("/api/pharmacies/{id}")
    PharmacyResponse findById(@PathVariable("id") Long id);
}
