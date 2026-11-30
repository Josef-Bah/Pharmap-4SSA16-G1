package tn.esprit.pharmap.gateway;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class GatewayHomeController {

	@GetMapping("/")
	ResponseEntity<Void> redirectToSwagger() {
		return ResponseEntity.status(HttpStatus.FOUND)
				.location(URI.create("/swagger-ui.html"))
				.build();
	}
}
