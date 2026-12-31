package tn.esprit.pharmap.gateway;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import reactor.core.publisher.Mono;

@RestController
public class ApiGatewayFallbackController {

    @RequestMapping("/fallback/drug-catalog")
    public Mono<ResponseEntity<Map<String, Object>>> drugCatalogFallback() {
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of(
                        "service", "drug-catalog-service",
                        "message", "The drug catalog is temporarily unavailable.",
                        "degraded", true
                )));
    }
}
