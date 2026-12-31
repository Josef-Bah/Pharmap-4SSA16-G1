package tn.esprit.pharmap.prescription.integration;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.esprit.pharmap.prescription.security.TestTokens;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Le jeton doit arriver jusqu'à pharmacy-service alors que le circuit breaker exécute l'appel Feign dans un autre
 * thread. Un vrai petit serveur HTTP joue le rôle de pharmacy-service et note l'en-tête reçu.
 */
@SpringBootTest
class FeignTokenRelayTest {

    private static final AtomicReference<String> RECEIVED = new AtomicReference<>();
    private static HttpServer pharmacyService;

    @Autowired
    private ReferenceChecker references;

    @DynamicPropertySource
    static void startFakePharmacyService(DynamicPropertyRegistry registry) throws IOException {
        pharmacyService = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        pharmacyService.createContext("/api/pharmacies/1", exchange -> {
            RECEIVED.set(String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
            byte[] body = "{\"id\":1,\"name\":\"Pharmacie Lafayette\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        pharmacyService.start();
        registry.add("pharmap.clients.pharmacy.url", () -> "http://localhost:" + pharmacyService.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        pharmacyService.stop(0);
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void theCallCarriesTheTokenOfTheUser() {
        SecurityContextHolder.getContext().setAuthentication(TestTokens.patient("patient-1"));
        references.requirePharmacy(1);
        assertThat(RECEIVED.get()).isEqualTo("Bearer jeton-patient-1");

        // l'appel suivant réutilise un thread du pool : il ne doit pas garder l'utilisateur précédent
        SecurityContextHolder.getContext().setAuthentication(TestTokens.patient("patient-2"));
        references.requirePharmacy(1);
        assertThat(RECEIVED.get()).isEqualTo("Bearer jeton-patient-2");

        SecurityContextHolder.clearContext();
        references.requirePharmacy(1);
        assertThat(RECEIVED.get()).isEqualTo("null");
    }
}
