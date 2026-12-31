package tn.esprit.pharmap.gateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/** La configuration de test ne déclare aucune route : un appel autorisé aboutit à 404, un refus à 401 ou 403. */
@SpringBootTest
class GatewaySecurityTest {

    @Autowired ApplicationContext context;
    @MockitoBean ReactiveJwtDecoder decoder;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToApplicationContext(context).build();
        for (String role : List.of("PATIENT", "ADMIN")) {
            when(decoder.decode(role)).thenReturn(Mono.just(new Jwt(role, Instant.now(), Instant.now().plusSeconds(300),
                    Map.of("alg", "RS256"), Map.of("realm_access", Map.of("roles", List.of(role))))));
        }
    }

    private HttpStatusCode call(HttpMethod method, String uri, String token) {
        return client.method(method).uri(uri)
                .headers(h -> { if (token != null) h.setBearerAuth(token); })
                .exchange().returnResult(String.class).getStatus();
    }

    @Test
    void publicReadsNeedNoToken() {
        assertThat(call(HttpMethod.GET, "/api/pharmacies", null)).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/api/drugs/1", null)).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/actuator/health", null)).isNotEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void documentationIsPublic() {
        assertThat(call(HttpMethod.GET, "/v3/api-docs/swagger-config", null)).isEqualTo(HttpStatus.OK);
    }

    @Test
    void everythingElseNeedsAToken() {
        assertThat(call(HttpMethod.POST, "/api/pharmacies", null)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(call(HttpMethod.GET, "/api/reservations/me", null)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(call(HttpMethod.POST, "/api/pharmacies", "PATIENT")).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void gatewayAdministrationIsForAdmins() {
        assertThat(call(HttpMethod.GET, "/actuator/gateway/routes", null)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(call(HttpMethod.GET, "/actuator/gateway/routes", "PATIENT")).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.GET, "/actuator/gateway/routes", "ADMIN")).isNotIn(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN);
    }
}
