package tn.esprit.pharmap.notification.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "User notifications (MongoDB)")
public class NotificationStatusController {

    @Value("${server.port}")
    private String port;

    @GetMapping("/status")
    @Operation(summary = "Check that the notification API is reachable")
    public Map<String, String> status() {
        return Map.of("service", "notification-service", "status", "UP", "port", port);
    }
}
