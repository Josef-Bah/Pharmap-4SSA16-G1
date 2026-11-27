package tn.esprit.pharmap.notification.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmap.notification.dto.AlertRequest;
import tn.esprit.pharmap.notification.entity.Alert;
import tn.esprit.pharmap.notification.service.AlertService;

import java.util.List;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
@Tag(name = "Alerts", description = "Stock restock alert subscriptions (MongoDB)")
public class AlertController {

    private final AlertService alertService;

    @GetMapping("/me")
    @Operation(summary = "Get alerts for a patient")
    public ResponseEntity<List<Alert>> getMyAlerts(@RequestParam String patientId) {
        return ResponseEntity.ok(alertService.findByPatient(patientId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an alert subscription")
    public ResponseEntity<Alert> create(@Valid @RequestBody AlertRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(alertService.create(request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an alert subscription")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        alertService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
