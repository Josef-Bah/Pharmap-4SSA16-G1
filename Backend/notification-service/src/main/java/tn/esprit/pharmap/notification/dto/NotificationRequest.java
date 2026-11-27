package tn.esprit.pharmap.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tn.esprit.pharmap.notification.entity.NotificationType;

import java.util.Map;

public record NotificationRequest(
        @NotBlank String userId,
        @NotNull NotificationType type,
        @NotBlank String title,
        @NotBlank String message,
        Map<String, Object> payload
) {}
