package tn.esprit.pharmap.notification.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmap.notification.dto.AlertRequest;
import tn.esprit.pharmap.notification.dto.AlertEvaluationResponse;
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
    @Operation(summary = "Get alerts for the authenticated patient")
    public ResponseEntity<List<Alert>> getMyAlerts(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(alertService.findByPatient(jwt.getSubject()));
    }

    @GetMapping("/{id}/evaluation")
    @Operation(summary = "Check whether an alert's medicine is valid and available in its subscribed city")
    public ResponseEntity<AlertEvaluationResponse> evaluate(
            @PathVariable String id,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(alertService.evaluate(id, jwt.getSubject()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an alert subscription")
    public ResponseEntity<Alert> create(
            @Valid @RequestBody AlertRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(alertService.create(request, jwt.getSubject()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an alert subscription")
    public ResponseEntity<Void> delete(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        alertService.delete(id, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}
