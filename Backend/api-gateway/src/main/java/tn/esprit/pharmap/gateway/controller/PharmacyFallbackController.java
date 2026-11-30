package tn.esprit.pharmap.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class PharmacyFallbackController {

    @GetMapping("/fallback/pharmacy")
    public ResponseEntity<Map<String, String>> pharmacyFallback() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of(
                        "service", "pharmacy-service",
                        "message", "Service Pharmacy temporairement indisponible"));
    }
}
