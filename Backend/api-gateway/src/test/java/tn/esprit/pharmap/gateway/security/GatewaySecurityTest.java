package tn.esprit.pharmap.gateway.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;

/**
 * Premier contrôle de la Gateway. Aucun microservice ne tourne pendant le test : une requête
 * acceptée finit donc en 503 (aucune instance), une requête refusée en 401 ou 403.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewaySecurityTest {

    @LocalServerPort int port;
    private WebTestClient client;
    @MockitoBean ReactiveJwtDecoder decoder;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port)
                .responseTimeout(Duration.ofSeconds(20)).build();
        when(decoder.decode("patient")).thenReturn(Mono.just(jwt("PATIENT")));
        when(decoder.decode("admin")).thenReturn(Mono.just(jwt("ADMIN")));
        when(decoder.decode("invalide")).thenReturn(Mono.error(new BadJwtException("signature invalide")));
    }

    private static Jwt jwt(String role) {
        return Jwt.withTokenValue("t").header("alg", "RS256").subject("u")
                .claim("realm_access", Map.of("roles", List.of(role))).build();
    }

    @ParameterizedTest(name = "{0} {1} par {2} : {3}")
    @CsvSource({
            "GET,    /api/stocks?drugId=1,             -,        503",
            "POST,   /api/stocks/check-availability,   -,        503",
            "GET,    /api/pharmacies/1,                -,        503",
            "GET,    /api/drugs,                       -,        503",
            "GET,    /api/stocks/pharmacy/1,           -,        401",
            "GET,    /api/stocks/pharmacy/1,           invalide, 401",
            "GET,    /api/stocks/pharmacy/1,           patient,  503",
            "DELETE, /api/stocks/1,                    -,        401",
            "POST,   /api/pharmacies,                  -,        401",
            "POST,   /api/pharmacies,                  patient,  403",
            "POST,   /api/pharmacies,                  admin,    503",
            "GET,    /api/reservations/me,             -,        401",
            "GET,    /actuator/gateway/routes,         -,        401",
            "GET,    /actuator/gateway/routes,         patient,  403",
            "GET,    /actuator/gateway/routes,         admin,    200",
            "GET,    /actuator/health,                 -,        200",
    })
    void accessRules(String method, String uri, String user, int expected) {
        client.method(HttpMethod.valueOf(method)).uri(uri)
                .headers(h -> {
                    if (!"-".equals(user)) {
                        h.setBearerAuth(user);
                    }
                })
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.valueOf(expected));
    }

    @Test
    void theBrowsersCorsPreflightNeedsNoToken() {
        client.options().uri("/api/stocks/pharmacy/1")
                .header("Origin", "http://localhost:4200")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:4200");
    }
}
