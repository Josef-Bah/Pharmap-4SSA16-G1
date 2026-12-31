package tn.esprit.pharmap.gateway;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * La route prescription pointe vers une adresse où rien n'écoute : un appel autorisé reçoit la réponse de repli (503)
 * du filtre CircuitBreaker, un appel refusé reçoit 401 ou 403 avant même d'être routé.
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
    @MockitoBean
    ReactiveJwtDecoder decoder;
    private WebTestClient client;

    /** Le jeton factice « PATIENT » porte le rôle PATIENT, etc. */
    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
        for (String role : List.of("PATIENT", "PHARMACIST", "ADMIN")) {
            when(decoder.decode(role)).thenReturn(Mono.just(new Jwt(role, Instant.now(), Instant.now().plusSeconds(300),
                    Map.of("alg", "RS256"), Map.of("sub", "id-" + role, "realm_access", Map.of("roles", List.of(role))))));
        }
    }

    private HttpStatus call(HttpMethod method, String uri, String token) {
        return HttpStatus.valueOf(client.method(method).uri(uri)
                .headers(h -> {
                    if (token != null) {
                        h.setBearerAuth(token);
                    }
                })
                .exchange().returnResult(String.class).getStatus().value());
    }

    @Test
    void stoppedServiceAnswersWithTheFallback() {
        client.get().uri("/api/prescriptions/1").headers(h -> h.setBearerAuth("PATIENT"))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.service").isEqualTo("prescription-service")
                .jsonPath("$.source").isEqualTo("api-gateway (circuit breaker)");
    }

    @Test
    void withoutTokenOnlyPublicReadsPass() {
        assertThat(call(HttpMethod.GET, "/api/prescriptions/me", null)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(call(HttpMethod.POST, "/api/drugs", null)).isEqualTo(HttpStatus.UNAUTHORIZED);
        // aucune route de test pour ces chemins : 404 signifie « autorisé »
        assertThat(call(HttpMethod.GET, "/api/pharmacies", null)).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/api/drugs/1", null)).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/actuator/health", null)).isNotIn(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN);
    }

    @Test
    void theCatalogueIsManagedByAdminsAndStockByPharmacists() {
        assertThat(call(HttpMethod.POST, "/api/drugs", "PATIENT")).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.POST, "/api/drugs", "ADMIN")).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PUT, "/api/stocks/1/1", "PATIENT")).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.PUT, "/api/stocks/1/1", "PHARMACIST")).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void gatewayAdministrationIsForAdmins() {
        assertThat(call(HttpMethod.GET, "/actuator/metrics", null)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(call(HttpMethod.GET, "/actuator/metrics", "PATIENT")).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
