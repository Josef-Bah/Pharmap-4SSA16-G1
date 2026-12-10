package tn.esprit.pharmap.gateway;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Réponse de repli du filtre CircuitBreaker (fallbackUri: forward:/fallback/{service}) :
 * quand le microservice est arrêté ou trop lent, le client reçoit tout de suite un 503
 * lisible au lieu d'une erreur de connexion ou d'une attente.
 */
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @RequestMapping("/{service}")
    public Mono<ResponseEntity<Map<String, Object>>> fallback(@PathVariable String service) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", 503);
        body.put("service", service);
        body.put("message", "Le service " + service + " est momentanément indisponible. Réessayez dans quelques instants.");
        body.put("source", "api-gateway (circuit breaker)");
        body.put("timestamp", Instant.now().toString());
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body));
    }
}
