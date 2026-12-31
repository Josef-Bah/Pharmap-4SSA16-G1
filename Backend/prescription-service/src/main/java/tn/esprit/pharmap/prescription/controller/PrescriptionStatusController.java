package tn.esprit.pharmap.prescription.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/prescriptions")
@Tag(name = "Prescriptions", description = "Prescription service endpoints")
public class PrescriptionStatusController {

    @Value("${server.port}")
    private String port;

    @GetMapping("/status")
    @Operation(summary = "Check that the prescription API is reachable")
    public Map<String, String> status() {
        return Map.of("service", "prescription-service", "status", "UP", "port", port);
    }
}
