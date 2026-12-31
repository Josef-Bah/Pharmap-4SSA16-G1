package tn.esprit.pharmap.stock.security;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.esprit.pharmap.stock.integration.ReferenceChecker;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Le jeton suit l'utilisateur jusqu'à pharmacy-service, alors que le circuit breaker exécute
 * l'appel OpenFeign dans un autre thread. Un vrai serveur HTTP joue le rôle de pharmacy-service.
 */
@SpringBootTest(properties = "pharmap.integration.validate-references=true")
@ActiveProfiles("test")
class FeignTokenRelayTest {

    private static final List<String> received = new CopyOnWriteArrayList<>();
    private static HttpServer server;

    @Autowired ReferenceChecker references;

    @DynamicPropertySource
    static void fakePharmacyService(DynamicPropertyRegistry registry) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/api/pharmacies/", exchange -> {
            received.add(String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
            byte[] body = "{\"id\":1}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        registry.add("pharmap.clients.pharmacy.url", () -> "http://localhost:" + server.getAddress().getPort());
    }

    @BeforeEach
    void reset() {
        received.clear();
    }

    @AfterEach
    void forgetUser() {
        SecurityContextHolder.clearContext();
    }

    @AfterAll
    static void stopServer() {
        server.stop(0);
    }

    @Test
    void theCallersTokenIsForwarded() {
        SecurityContextHolder.getContext().setAuthentication(TestTokens.authentication("pharmacien", 1L, "PHARMACIST"));

        references.assertPharmacyExists(1);

        assertThat(received).containsExactly("Bearer jeton-pharmacien");
    }

    @Test
    void theNextCallDoesNotInheritThePreviousUsersToken() {
        SecurityContextHolder.getContext().setAuthentication(TestTokens.authentication("admin", null, "ADMIN"));
        references.assertPharmacyExists(1);
        SecurityContextHolder.clearContext();

        references.assertPharmacyExists(1);         // appel public, sans utilisateur

        assertThat(received).containsExactly("Bearer jeton-admin", "null");
    }
}
