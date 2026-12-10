package tn.esprit.pharmap.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * La route prescription pointe vers une adresse où rien n'écoute : le filtre CircuitBreaker
 * doit renvoyer la réponse de repli (503) au lieu d'une erreur de connexion.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.cloud.gateway.server.webflux.routes[0].id=prescription-service",
        "spring.cloud.gateway.server.webflux.routes[0].uri=http://localhost:1",
        "spring.cloud.gateway.server.webflux.routes[0].predicates[0]=Path=/api/prescriptions/**",
        "spring.cloud.gateway.server.webflux.routes[0].filters[0].name=CircuitBreaker",
        "spring.cloud.gateway.server.webflux.routes[0].filters[0].args.name=prescriptionService",
        "spring.cloud.gateway.server.webflux.routes[0].filters[0].args.fallbackUri=forward:/fallback/prescription-service"
})
class ApiGatewayApplicationTests {

    @LocalServerPort
    int port;

    @Test
    void stoppedServiceAnswersWithTheFallback() {
        WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build()
                .get().uri("/api/prescriptions/1")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("prescription-service")
                .jsonPath("$.source").isEqualTo("api-gateway (circuit breaker)");
    }
}
