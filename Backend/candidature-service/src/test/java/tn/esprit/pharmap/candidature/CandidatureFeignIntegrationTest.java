package tn.esprit.pharmap.candidature;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tn.esprit.pharmap.candidature.repository.ApplicationRepository;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.http.MediaType.APPLICATION_JSON;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CandidatureFeignIntegrationTest {

    private static final HttpServer CANDIDATE_SERVER = startServer(true);
    private static final HttpServer JOB_SERVER = startServer(false);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ApplicationRepository applications;

    @Autowired
    private CircuitBreakerRegistry circuitBreakers;

    @DynamicPropertySource
    static void configureRemoteServices(DynamicPropertyRegistry properties) {
        properties.add("pharmap.integration.validate-references", () -> true);
        properties.add("pharmap.clients.candidat.url",
                () -> "http://localhost:" + CANDIDATE_SERVER.getAddress().getPort());
        properties.add("pharmap.clients.job.url",
                () -> "http://localhost:" + JOB_SERVER.getAddress().getPort());
    }

    @BeforeEach
    void clearApplications() {
        applications.deleteAll();
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }

    @AfterAll
    static void stopRemoteServices() {
        CANDIDATE_SERVER.stop(0);
        JOB_SERVER.stop(0);
    }

    @Test
    void createsAndReadsAnApplicationEnrichedFromBothFeignServices() throws Exception {
        MvcResult created = mvc.perform(post("/mic3/candidature/applications")
                        .contentType(APPLICATION_JSON)
                        .content("{\"candidateId\":1,\"jobId\":10,\"motivation\":\"Motivée\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.motivation").value("Motivée"))
                .andReturn();

        mvc.perform(get(created.getResponse().getHeader("Location")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidate.firstname").value("Ada"))
                .andExpect(jsonPath("$.candidate.address.city").value("Tunis"))
                .andExpect(jsonPath("$.job.name").value("Développeuse"))
                .andExpect(jsonPath("$.job.available").value(true));
    }

    @Test
    void missingRemoteReferencesReturn404AndUnavailableJobsReturn409() throws Exception {
        submitApplication(404, 10).andExpect(status().isNotFound());
        submitApplication(1, 404).andExpect(status().isNotFound());
        submitApplication(1, 11).andExpect(status().isConflict());
        submitApplication(1, 409).andExpect(status().isConflict());
    }

    @Test
    void duplicateApplicationsReturn409() throws Exception {
        submitApplication(1, 10).andExpect(status().isCreated());
        submitApplication(1, 10).andExpect(status().isConflict());
    }

    @Test
    void malformedRemotePayloadReturns502AndUnavailableServiceReturns503() throws Exception {
        submitApplication(1, 13).andExpect(status().isBadGateway());
        submitApplication(1, 503).andExpect(status().isServiceUnavailable());
    }

    private org.springframework.test.web.servlet.ResultActions submitApplication(long candidateId, long jobId)
            throws Exception {
        return mvc.perform(post("/mic3/candidature/applications")
                .contentType(APPLICATION_JSON)
                .content("{\"candidateId\":" + candidateId + ",\"jobId\":" + jobId
                        + ",\"motivation\":\"Motivée\"}"));
    }

    private static HttpServer startServer(boolean candidateService) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> respond(exchange, candidateService));
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to start local Feign test server", exception);
        }
    }

    private static void respond(HttpExchange exchange, boolean candidateService) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String id = path.substring(path.lastIndexOf('/') + 1);
        int status = 200;
        String body;
        if ("404".equals(id)) {
            status = 404;
            body = "{\"message\":\"not found\"}";
        } else if ("503".equals(id)) {
            status = 503;
            body = "{\"message\":\"unavailable\"}";
        } else if (!candidateService && "409".equals(id)) {
            status = 409;
            body = "{\"message\":\"job unavailable\"}";
        } else if (!candidateService && "11".equals(id)) {
            body = "{\"id\":11,\"name\":\"Fermée\",\"description\":\"Offre close\","
                    + "\"available\":false,\"date\":\"2026-12-01\"}";
        } else if (!candidateService && "13".equals(id)) {
            body = "{malformed-json";
        } else if (candidateService) {
            body = "{\"id\":" + id + ",\"firstname\":\"Ada\",\"lastname\":\"Lovelace\","
                    + "\"email\":\"ada@example.test\",\"address\":{\"street\":\"1 rue\","
                    + "\"city\":\"Tunis\",\"postalCode\":\"1000\",\"country\":\"TN\"}}";
        } else {
            body = "{\"id\":" + id + ",\"name\":\"Développeuse\",\"description\":\"Offre\","
                    + "\"available\":true,\"date\":\"2026-12-01\"}";
        }

        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, response.length);
        try (var output = exchange.getResponseBody()) {
            output.write(response);
        }
    }
}
