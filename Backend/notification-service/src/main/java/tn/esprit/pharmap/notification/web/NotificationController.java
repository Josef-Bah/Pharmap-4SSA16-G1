package tn.esprit.pharmap.notification.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NotificationController {

	@GetMapping({"/api/alerts/me", "/api/notifications/me"})
	public List<Object> list() {
		return List.of();
	}
}
