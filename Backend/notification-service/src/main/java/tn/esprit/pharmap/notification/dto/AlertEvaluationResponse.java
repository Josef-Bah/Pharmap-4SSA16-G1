package tn.esprit.pharmap.notification.dto;

public record AlertEvaluationResponse(
        String alertId,
        Long drugId,
        String drugName,
        boolean active,
        int availableQuantity,
        String status
) {
}
