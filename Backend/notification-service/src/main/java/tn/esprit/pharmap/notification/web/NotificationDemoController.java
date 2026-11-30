package tn.esprit.pharmap.notification.web;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
class NotificationDemoController {

	@GetMapping("/me")
	@Operation(summary = "List current user's notifications", description = "Gateway smoke-test endpoint. Returns an empty list until authentication and notification persistence are implemented.")
	List<Map<String, Object>> listCurrentUserNotifications(
			@RequestParam(defaultValue = "true") boolean unread) {
		return List.of();
	}
}
