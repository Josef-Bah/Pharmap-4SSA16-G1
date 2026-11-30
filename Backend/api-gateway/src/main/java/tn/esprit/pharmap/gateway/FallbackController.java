package tn.esprit.pharmap.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FallbackController {

	@RequestMapping("/fallback/stock")
	public ResponseEntity<StockFallbackResponse> stockFallback() {
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body(new StockFallbackResponse(
						"stock-service",
						"Stock Service temporairement indisponible",
						true));
	}

	public record StockFallbackResponse(String service, String message, boolean degraded) {
	}
}
