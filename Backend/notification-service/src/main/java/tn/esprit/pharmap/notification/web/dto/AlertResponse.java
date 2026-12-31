package tn.esprit.pharmap.notification.web.dto;

import tn.esprit.pharmap.notification.model.Alert;

import java.time.Instant;

public record AlertResponse(String id, Long drugId, String drugName, String city, Instant createdAt) {

    public static AlertResponse from(Alert alert) {
        return new AlertResponse(alert.id(), alert.drugId(), alert.drugName(), alert.city(), alert.createdAt());
    }
}
