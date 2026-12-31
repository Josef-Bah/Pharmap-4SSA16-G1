package tn.esprit.pharmap.reservation.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/reservations")
@Tag(name = "Reservations", description = "Reservation service endpoints")
public class ReservationStatusController {

    @Value("${server.port}")
    private String port;

    @GetMapping("/status")
    @Operation(summary = "Check that the reservation API is reachable")
    public Map<String, String> status() {
        return Map.of("service", "reservation-service", "status", "UP", "port", port);
    }
}
