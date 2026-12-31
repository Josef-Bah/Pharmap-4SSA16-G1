package tn.esprit.pharmap.gateway;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;

class UserIdHeaderFilterTest {

    private static String headerSeenByTheService(ServerWebExchange exchange) {
        AtomicReference<String> seen = new AtomicReference<>();
        new UserIdHeaderFilter().filter(exchange, e -> {
            seen.set(e.getRequest().getHeaders().getFirst("X-Patient-Id"));
            return Mono.empty();
        }).block();
        return seen.get();
    }

    private static MockServerWebExchange forged() {
        return MockServerWebExchange.from(MockServerHttpRequest.get("/api/prescriptions/me")
                .header("X-Patient-Id", "quelqu-un-d-autre"));
    }

    @Test
    void theHeaderComesFromTheTokenNotFromTheClient() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256").subject("id-sami").build();
        ServerWebExchange exchange = forged().mutate().principal(Mono.just(new JwtAuthenticationToken(jwt))).build();
        assertThat(headerSeenByTheService(exchange)).isEqualTo("id-sami");
    }

    @Test
    void aForgedHeaderIsRemovedWithoutToken() {
        assertThat(headerSeenByTheService(forged())).isNull();
    }
}
